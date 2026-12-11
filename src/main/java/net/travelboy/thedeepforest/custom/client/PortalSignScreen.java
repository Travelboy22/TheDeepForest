package net.travelboy.thedeepforest.custom.client;

import net.travelboy.thedeepforest.custom.PortalSignNetwork;
import net.travelboy.thedeepforest.custom.PortalSignNetwork.Candidate;
import net.travelboy.thedeepforest.custom.PortalSignNetwork.OpenSign;
import net.travelboy.thedeepforest.custom.PortalSignNetwork.SignAction;


import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;

import java.util.List;

/**
 * The Portal Sign screen. Main page: rename, Overworld/Nether toggle (Deep Forest portals only), current link.
 * "Override" page: nearby portals in the other dimension(s) to link to, a page at a time.
 */
public class PortalSignScreen extends Screen {
	private static final int ROW_HEIGHT = 22; // button 20 + spacing 2
	private OpenSign data;
	private boolean linkPage = false;
	private boolean overrideList = false; // which list the link page shows: natural (false) or admin override (true)
	private int scroll = 0; // first visible row of the link list
	private int listSize = 0;
	private EditBox nameBox;
	private String pendingName = null; // keeps typed text across refreshes
	private LinearLayout layout;
	private boolean compact = false; // tight spacing and no help paragraphs, for short windows

	public PortalSignScreen(OpenSign data) {
		super(Component.literal("Portal Sign"));
		this.data = data;
	}

	/** Open the screen, or refresh it in place if it's already showing this portal. */
	public static void openOrUpdate(OpenSign data) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof PortalSignScreen open && open.data.portal().equals(data.portal()) && open.data.dim().equals(data.dim())) {
			open.data = data;
			open.pendingName = null;
			open.rebuildWidgets();
		} else if (!data.refresh()) { // a refresh after closing (e.g. Done saved the name) must not reopen it
			mc.setScreen(new PortalSignScreen(data));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void send(int action, String text, String targetDim, BlockPos target) {
		PortalSignNetwork.CHANNEL.sendToServer(new SignAction(data.portal(), action, text, targetDim, target));
	}

	@Override
	protected void init() {
		// The full page can be taller than a small window (854x480 at GUI scale 2 is 240 high): measure it first
		// and fall back to the compact page, so the title and Done never end up off screen.
		buildLayout(false);
		if (layout.getHeight() > this.height - 8)
			buildLayout(true);
		layout.visitWidgets(this::addRenderableWidget);
		repositionElements();
	}

	private void buildLayout(boolean compact) {
		this.compact = compact;
		layout = LinearLayout.vertical().spacing(compact ? 3 : 6);
		layout.defaultCellSetting().alignHorizontallyCenter();
		if (linkPage)
			buildLinkPage();
		else
			buildMainPage();
		layout.arrangeElements();
	}

	@Override
	protected void repositionElements() {
		if (layout == null) {
			super.repositionElements();
			return;
		}
		layout.arrangeElements();
		FrameLayout.centerInRectangle(layout, this.getRectangle());
	}

	private void buildMainPage() {
		layout.addChild(new StringWidget(Component.literal("Deep Forest Portal").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), this.font));
		layout.addChild(new StringWidget(Component.literal(PortalSignNetwork.dimLabel(data.dim()) + "  " + data.portal().getX() + ", " + data.portal().getY() + ", " + data.portal().getZ()).withStyle(ChatFormatting.GRAY), this.font));

		// --- name
		LinearLayout nameRow = layout.addChild(LinearLayout.horizontal().spacing(4));
		nameBox = new EditBox(this.font, 0, 0, 180, 20, Component.literal("Portal name"));
		nameBox.setMaxLength(32);
		nameBox.setHint(Component.literal("Unnamed portal").withStyle(ChatFormatting.DARK_GRAY));
		nameBox.setValue(pendingName != null ? pendingName : data.name());
		nameBox.setResponder(text -> pendingName = text);
		nameRow.addChild(nameBox);
		// clears the portal's name (back to "Unnamed portal"); typing a name and pressing Done saves it
		nameRow.addChild(Button.builder(Component.literal("Clear name"), b -> {
			pendingName = "";
			nameBox.setValue("");
			send(PortalSignNetwork.ACTION_RENAME, "", "", BlockPos.ZERO);
		}).width(70).build());

		// --- where it leads (only for portals in the Deep Forest)
		if (data.deepForestSide()) {
			if (data.splitSides()) {
				// two partners + this sign: each side goes somewhere different, the toggle no longer applies
				layout.addChild(new StringWidget(Component.literal("Split sides: ").withStyle(ChatFormatting.GOLD)
						.append(Component.literal("sign side → Overworld, back side → Nether").withStyle(ChatFormatting.WHITE)), this.font));
			} else {
				String where = data.toNether() ? "Nether" : "Overworld";
				layout.addChild(Button.builder(Component.literal("Leads to: " + where), b -> send(PortalSignNetwork.ACTION_TOGGLE, "", "", BlockPos.ZERO)).width(244).build());
				addHelp("Tip: travel through once to the Overworld and once to the Nether. With partners in both, "
						+ "this portal's sign side will lead to the Overworld and its back side to the Nether.");
			}
		}
		if (!data.partnersText().isEmpty())
			layout.addChild(new StringWidget(Component.literal("Travel partners: ").withStyle(ChatFormatting.GRAY).append(Component.literal(data.partnersText()).withStyle(ChatFormatting.AQUA)), this.font));

		// --- link status
		boolean linked = !data.linkText().isEmpty();
		layout.addChild(new StringWidget(linked
				? Component.literal("Linked to: ").withStyle(ChatFormatting.GRAY).append(Component.literal(data.linkText()).withStyle(ChatFormatting.GREEN))
				: Component.literal("Not linked: uses the nearest portal").withStyle(ChatFormatting.GRAY), this.font));
		if (linked && data.deepForestSide())
			layout.addChild(new StringWidget(Component.literal(data.splitSides()
					? "(the link only changes the side that leads to its dimension)"
					: "(the link overrides the Overworld/Nether toggle)").withStyle(ChatFormatting.DARK_GRAY), this.font));

		// --- linking: everyone gets the nearby list; creative/operators also get the wider admin override list
		int count = data.candidates().size();
		addHelp("Linking: normally a portal takes you to the nearest portal on the other side. "
				+ "Pick a specific portal in the other dimension to always go there instead (one-way). "
				+ count + " portal" + (count == 1 ? "" : "s") + " nearby to choose from.");
		LinearLayout linkRow = layout.addChild(LinearLayout.horizontal().spacing(4));
		linkRow.addChild(Button.builder(Component.literal("Link to a nearby portal..."), b -> openList(false)).width(linked ? 160 : 244).build());
		if (linked)
			linkRow.addChild(Button.builder(Component.literal("Clear link"), b -> send(PortalSignNetwork.ACTION_UNLINK, "", "", BlockPos.ZERO)).width(80).build());
		if (data.canOverride()) {
			int wideCount = data.overrideCandidates().size();
			layout.addChild(Button.builder(Component.literal("Admin override: any portal (" + wideCount + ")...").withStyle(ChatFormatting.GOLD), b -> openList(true)).width(244).build());
		}

		layout.addChild(Button.builder(Component.literal("Done"), b -> saveNameAndClose()).width(100).build());
	}

	private void openList(boolean override) {
		linkPage = true;
		overrideList = override;
		scroll = 0;
		rebuildWidgets();
	}

	/** How many portal rows fit on screen around the title, help text and buttons (at least 3). */
	private int visibleRows() {
		return Math.max(3, (this.height - 150) / ROW_HEIGHT);
	}

	private void scrollBy(int rows) {
		int max = Math.max(0, listSize - visibleRows());
		int next = Math.max(0, Math.min(max, scroll + rows));
		if (next != scroll) {
			scroll = next;
			rebuildWidgets();
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
		if (linkPage && listSize > visibleRows() && scrollY != 0) {
			scrollBy(scrollY > 0 ? -1 : 1);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollY);
	}

	/** Done (or Enter in the name box): save the typed name if it changed, then close. */
	private void saveNameAndClose() {
		if (nameBox != null) {
			String typed = nameBox.getValue().trim();
			if (!typed.equals(data.name().trim()))
				send(PortalSignNetwork.ACTION_RENAME, typed, "", BlockPos.ZERO);
		}
		onClose();
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (!linkPage && nameBox != null && nameBox.isFocused() && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
			saveNameAndClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	private void buildLinkPage() {
		boolean wide = overrideList && data.canOverride();
		List<Candidate> list = wide ? data.overrideCandidates() : data.candidates();
		layout.addChild(new StringWidget(wide
				? Component.literal("Admin override: link to any portal").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				: Component.literal("Link this portal to...").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD), this.font));
		String scope = data.deepForestSide() ? "Overworld and Nether portals" : "Deep Forest portals";
		layout.addChild(new StringWidget(Component.literal("Showing " + (wide ? "all " : "nearby ") + scope + " (one-way link)").withStyle(ChatFormatting.GRAY), this.font));

		if (list.isEmpty()) {
			long range = wide ? data.wideRange() : data.naturalRange(); // configured, in Deep Forest blocks
			layout.addChild(new StringWidget(Component.literal("No portals found nearby in the other dimension.").withStyle(ChatFormatting.YELLOW), this.font));
			layout.addChild(help(data.deepForestSide()
					? "Portals show up here once they've been lit (or traveled through) and are within about " + (range * 64) + " blocks (Overworld) or "
							+ (range * 8) + " blocks (Nether) of where this portal leads."
					: "Deep Forest portals show up here once they've been lit (or traveled through) and are within about " + range
							+ " blocks of where this portal leads in the Deep Forest."));
		} else {
			addHelp("Click a portal to make it this portal's travel partner in that dimension (replaces the current one).");
			// scrolling list: as many rows as fit on screen, scroll with the mouse wheel or the arrow buttons
			int visible = visibleRows();
			listSize = list.size();
			scroll = Math.max(0, Math.min(scroll, list.size() - visible));
			boolean scrolls = list.size() > visible;
			LinearLayout listArea = layout.addChild(LinearLayout.horizontal().spacing(4));
			LinearLayout rows = listArea.addChild(LinearLayout.vertical().spacing(2));
			for (int i = scroll; i < Math.min(list.size(), scroll + visible); i++) {
				Candidate c = list.get(i);
				boolean isCurrent = c.name().contains("(current ");
				Component label = Component.literal(c.name()).withStyle(isCurrent ? ChatFormatting.GREEN : ChatFormatting.WHITE)
						.append(Component.literal("  " + PortalSignNetwork.dimLabel(c.dim()) + " " + c.pos().getX() + ", " + c.pos().getZ() + "  ~" + c.distance() + " blocks").withStyle(ChatFormatting.GRAY));
				Button row = rows.addChild(Button.builder(label, b -> {
					send(PortalSignNetwork.ACTION_LINK, "", c.dim(), c.pos());
					linkPage = false;
				}).width(scrolls ? 300 : 324).build());
				row.active = !isCurrent; // already the partner
			}
			if (scrolls) { // scrollbar column: up / position / down
				LinearLayout bar = listArea.addChild(LinearLayout.vertical().spacing(2));
				Button up = bar.addChild(Button.builder(Component.literal("▲"), b -> scrollBy(-1)).width(20).build());
				bar.addChild(new StringWidget(20, 9, Component.literal(String.valueOf(scroll + 1)).withStyle(ChatFormatting.DARK_GRAY), this.font));
				Button down = bar.addChild(Button.builder(Component.literal("▼"), b -> scrollBy(1)).width(20).build());
				up.active = scroll > 0;
				down.active = scroll < list.size() - visible;
				layout.addChild(new StringWidget(Component.literal("Showing " + (scroll + 1) + " to " + Math.min(list.size(), scroll + visible) + " of " + list.size() + "  (scroll for more)").withStyle(ChatFormatting.DARK_GRAY), this.font));
			}
		}
		layout.addChild(Button.builder(Component.literal("Back"), b -> {
			linkPage = false;
			rebuildWidgets();
		}).width(100).build());
	}

	/** 1.20.1 has no spaced LinearLayout: a one-row / one-column grid with spacing does the same job. */
	private static final class LinearLayout extends GridLayout {
		private final boolean vertical;
		private int next = 0;

		private LinearLayout(boolean vertical) {
			this.vertical = vertical;
		}

		static LinearLayout vertical() {
			return new LinearLayout(true);
		}

		static LinearLayout horizontal() {
			return new LinearLayout(false);
		}

		@Override
		public LinearLayout spacing(int spacing) {
			super.spacing(spacing);
			return this;
		}

		<T extends LayoutElement> T addChild(T child) {
			return vertical ? addChild(child, next++, 0) : addChild(child, 0, next++);
		}
	}

	/** Adds a help paragraph, except on the compact page. */
	private void addHelp(String text) {
		if (!compact)
			layout.addChild(help(text));
	}

	/** Wrapped grey help text. */
	private net.minecraft.client.gui.components.MultiLineTextWidget help(String text) {
		return new net.minecraft.client.gui.components.MultiLineTextWidget(Component.literal(text).withStyle(ChatFormatting.GRAY), this.font).setMaxWidth(300).setCentered(true);
	}

	/** Hooks the server's "open sign" message up to this screen (client only). */
	public static class ClientSetup {
		public static void handle(OpenSign payload) {
			openOrUpdate(payload);
		}
	}
}
