package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;
import net.travelboy.thedeepforest.block.PortalSignBlock;
import net.travelboy.thedeepforest.block.DeepForestPortalBlock;

import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;

import java.lang.reflect.Method;
import java.util.Optional;

import com.mojang.math.Transformation;
import org.joml.Vector3f;
import org.joml.Quaternionf;

/**
 * Floating text on a portal, made from vanilla text display entities (tagged so we can find them again):
 * <ul>
 * <li>On the Portal Sign: the portal's name, where it leads and which portal it connects to, so players can read a
 * portal at a glance without opening the sign.</li>
 * <li>On the top portal block, only when the portal has split sides: "→ Overworld" on the sign side, "→ Nether" on the back.</li>
 * </ul>
 * Everything is rebuilt by {@link #refreshForPortal} whenever the name, the sign or the travel partners change.
 * Labels loaded from disk are checked against the world and dropped if they no longer belong there.
 */
public final class PortalSignLabels {
	public static final String TAG = "the_deep_forest_portal_name";
	public static final String BACK_TAG = "the_deep_forest_portal_side";

	// TextDisplay/Display setters are private: looked up once and cached
	private static Method SET_TEXT, SET_LINE_WIDTH, SET_BACKGROUND, SET_FLAGS, SET_BILLBOARD, SET_TRANSFORMATION, SET_VIEW_RANGE;
	private static boolean reflectionReady = false, reflectionFailed = false;

	private PortalSignLabels() {
	}

	/** Rebuild the labels for the portal this sign hangs on. */
	public static void update(ServerLevel level, BlockPos signPos) {
		BlockState state = level.getBlockState(signPos);
		if (!state.is(TheDeepForestModBlocks.PORTAL_SIGN.get())) {
			remove(level, signPos);
			return;
		}
		BlockPos portalTop = PortalSignBlock.supportOf(state, signPos).below();
		if (!level.getBlockState(portalTop).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())) {
			remove(level, signPos);
			return;
		}
		refreshForPortal(level, DeepForestPortalBlock.bottomOf(level, portalTop));
	}

	/** What the labels of a portal should be right now. */
	private record Expected(boolean isPortal, Direction signDir, String name, boolean split) {
		int count(String tag) {
			if (!isPortal || signDir == null)
				return 0;
			return tag.equals(TAG) ? 1 : (split ? 2 : 0); // the sign always shows the portal's details
		}
	}

	private static Expected expected(ServerLevel level, BlockPos portalBottom) {
		boolean isPortal = level.getBlockState(portalBottom).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get());
		if (!isPortal)
			return new Expected(false, null, null, false);
		Optional<PortalRegistry.Entry> entry = PortalRegistry.get(level.getServer()).find(DeepForestPortalBlock.dimId(level), portalBottom);
		Direction signDir = DeepForestPortalBlock.signFacing(level, portalBottom).orElse(null);
		boolean split = entry.isPresent() && DeepForestPortalBlock.isSplit(level, entry.get());
		String name = entry.map(e -> e.name).filter(n -> n != null && !n.isBlank()).orElse(null);
		return new Expected(true, signDir, name, split);
	}

	/** Rebuild every label of one portal (sign label on whichever side has the sign, and the split-side labels). */
	public static void refreshForPortal(ServerLevel level, BlockPos portalBottom) {
		if (!level.isLoaded(portalBottom))
			return;
		BlockPos topFrame = portalBottom.above(2);
		removeBack(level, topFrame);
		for (Direction dir : Direction.Plane.HORIZONTAL)
			remove(level, topFrame.relative(dir));
		Expected e = expected(level, portalBottom);
		if (!e.isPortal() || e.signDir() == null)
			return;
		Optional<PortalRegistry.Entry> entry = PortalRegistry.get(level.getServer()).find(DeepForestPortalBlock.dimId(level), portalBottom);
		List<Component> lines = signLines(level, entry.orElse(null), e.split());
		spawnSignLabel(level, topFrame.relative(e.signDir()), e.signDir(), lines);
		if (e.split()) { // on the top portal block: sign side → Overworld, back side → Nether
			BlockPos portalTop = portalBottom.above();
			spawnSideLabel(level, portalTop, e.signDir(), Component.literal("→ Overworld").withStyle(ChatFormatting.AQUA));
			spawnSideLabel(level, portalTop, e.signDir().getOpposite(), Component.literal("→ Nether").withStyle(ChatFormatting.RED));
		}
	}

	/**
	 * Other portals show this portal's name as their destination, so when it changes (or this portal disappears)
	 * their signs need rebuilding too. Only portals in loaded chunks are touched; the rest catch up via
	 * {@link #refreshIfStale} or the next change.
	 */
	public static void refreshDependents(net.minecraft.server.MinecraftServer server, String dim, BlockPos pos) {
		for (PortalRegistry.Entry other : PortalRegistry.get(server).pointingAt(dim, pos)) {
			ServerLevel otherLevel = server.getLevel(DeepForestPortalBlock.levelKey(other.dim));
			if (otherLevel != null && otherLevel.isLoaded(other.pos))
				refreshForPortal(otherLevel, other.pos);
		}
	}

	// ------------------------------------------------------------------ what the sign says

	private static final int MAX_NAME_CHARS = 30, MAX_TARGET_CHARS = 16;

	/**
	 * The text on the sign: the portal's name, then for each way through it the destination dimension and the portal
	 * it will arrive at (the linked portal, the remembered travel partner, or "nearest portal" before the first trip).
	 * Mirrors the order DeepForestPortalBlock#getPortalDestination uses: link, then partner, then nearest/new.
	 */
	private static List<Component> signLines(ServerLevel level, PortalRegistry.Entry e, boolean split) {
		List<Component> out = new ArrayList<>();
		if (e != null && e.name != null && !e.name.isBlank())
			out.add(Component.literal(clip(e.name, MAX_NAME_CHARS)).withStyle(ChatFormatting.GREEN));
		else
			out.add(Component.literal("Unnamed portal").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		if (e == null) {
			out.add(dimLine("", DeepForestPortalBlock.normalDestination(level, new PortalRegistry.Entry(DeepForestPortalBlock.dimId(level), BlockPos.ZERO, "", false, Optional.empty(), Optional.empty(), java.util.Map.of()))));
			out.add(Component.literal("nearest portal").withStyle(ChatFormatting.GRAY));
			return out;
		}
		if (split) { // sign side to the Overworld, back to the Nether
			out.add(dimLine("Front ", Level.OVERWORLD));
			out.add(targetLine(level, e, Level.OVERWORLD.location().toString(), true));
			out.add(dimLine("Back ", Level.NETHER));
			out.add(targetLine(level, e, Level.NETHER.location().toString(), true));
			return out;
		}
		ResourceKey<Level> dest = e.hasLink() ? DeepForestPortalBlock.levelKey(e.linkDim.get()) : DeepForestPortalBlock.normalDestination(level, e);
		out.add(dimLine("", dest));
		out.add(targetLine(level, e, dest.location().toString(), false));
		return out;
	}

	private static Component dimLine(String prefix, ResourceKey<Level> dim) {
		String name;
		ChatFormatting color;
		if (dim == Level.NETHER) {
			name = "Nether";
			color = ChatFormatting.RED;
		} else if (dim == DeepForestPortalBlock.DEEP_FOREST) {
			name = "Deep Forest";
			color = ChatFormatting.DARK_AQUA;
		} else {
			name = "Overworld";
			color = ChatFormatting.AQUA;
		}
		return Component.literal(prefix + "\u2192 " + name).withStyle(color);
	}

	/** Where travelling through this side ends up: "Linked: ...", the partner's name or coordinates, or "nearest portal". */
	private static Component targetLine(ServerLevel level, PortalRegistry.Entry e, String destDim, boolean split) {
		if (e.hasLink() && (!split || e.linkDim.get().equals(destDim)))
			return Component.literal("Linked: ").withStyle(ChatFormatting.YELLOW).append(describe(level, e.linkDim.get(), e.linkPos.get()));
		Optional<BlockPos> pair = e.pairIn(destDim);
		if (pair.isPresent())
			return describe(level, destDim, pair.get());
		return Component.literal("nearest portal").withStyle(ChatFormatting.GRAY);
	}

	/** A portal's name, or its coordinates if it has none. */
	private static Component describe(ServerLevel level, String dim, BlockPos pos) {
		Optional<PortalRegistry.Entry> other = PortalRegistry.get(level.getServer()).find(dim, pos);
		if (other.isPresent() && other.get().name != null && !other.get().name.isBlank())
			return Component.literal(clip(other.get().name, MAX_TARGET_CHARS)).withStyle(ChatFormatting.WHITE);
		return Component.literal("at " + pos.getX() + ", " + pos.getZ()).withStyle(ChatFormatting.WHITE);
	}

	private static String clip(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
	}

	/** Only rebuild when the labels present don't match what should be there (avoids respawning entities on every sign click). */
	public static void refreshIfStale(ServerLevel level, BlockPos portalBottom) {
		if (!level.isLoaded(portalBottom))
			return;
		Expected e = expected(level, portalBottom);
		BlockPos topFrame = portalBottom.above(2);
		int names = 0;
		for (Direction dir : Direction.Plane.HORIZONTAL)
			names += level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(topFrame.relative(dir)).inflate(0.25), d -> d.getTags().contains(TAG)).size();
		int sides = level.getEntitiesOfClass(Display.TextDisplay.class, backBox(topFrame), d -> d.getTags().contains(BACK_TAG)).size();
		if (names != e.count(TAG) || sides != e.count(BACK_TAG))
			refreshForPortal(level, portalBottom);
	}

	/** Remove the label on a sign. */
	public static void remove(ServerLevel level, BlockPos signPos) {
		for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(signPos).inflate(0.25), e -> e.getTags().contains(TAG)))
			d.discard();
	}

	/** A sign was taken off: remove its label and the split-side labels of its portal. */
	public static void removeForSign(ServerLevel level, BlockPos signPos, Direction facing) {
		remove(level, signPos);
		removeBack(level, signPos.relative(facing.getOpposite()));
	}

	private static AABB backBox(BlockPos topFrame) {
		return new AABB(topFrame.below()).expandTowards(0, 1, 0).inflate(0.1);
	}

	private static void removeBack(ServerLevel level, BlockPos topFrame) {
		for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, backBox(topFrame), e -> e.getTags().contains(BACK_TAG)))
			d.discard();
	}

	// ------------------------------------------------------------------ cleanup of labels left behind

	/**
	 * Labels are saved with the chunk. If their portal or sign disappeared without the usual removal (world edits,
	 * /fill, another mod moving blocks, a partner portal lost while this chunk was unloaded), they'd hang around
	 * forever. When a label loads from disk, check that its block is still there and drop it otherwise.
	 */
	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Cleanup {
		@SubscribeEvent
		public static void onJoin(EntityJoinLevelEvent event) {
			if (!event.loadedFromDisk() || !(event.getEntity() instanceof Display.TextDisplay label) || !(event.getLevel() instanceof ServerLevel level))
				return;
			boolean isName = label.getTags().contains(TAG), isSide = label.getTags().contains(BACK_TAG);
			if (!isName && !isSide)
				return;
			BlockPos at = label.blockPosition();
			if (!level.isLoaded(at))
				return; // can't check safely right now: keep it
			BlockState state = level.getBlockState(at);
			if (isName && !state.is(TheDeepForestModBlocks.PORTAL_SIGN.get()))
				event.setCanceled(true);
			else if (isSide) {
				if (!state.is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())) {
					event.setCanceled(true);
					return;
				}
				// still split? only checked when the sign spots around the frame are loaded too
				BlockPos bottom = DeepForestPortalBlock.bottomOf(level, at);
				BlockPos topFrame = bottom.above(2);
				for (Direction dir : Direction.Plane.HORIZONTAL)
					if (!level.isLoaded(topFrame.relative(dir)))
						return;
				Optional<PortalRegistry.Entry> entry = PortalRegistry.get(level.getServer()).find(DeepForestPortalBlock.dimId(level), bottom);
				if (entry.isEmpty() || !DeepForestPortalBlock.isSplit(level, entry.get()))
					event.setCanceled(true);
			}
		}
	}

	// ------------------------------------------------------------------ spawning

	/**
	 * Text scale on the plaque, from the config (signLabelScale, default 0.33). One line is 10 font pixels = 0.25
	 * blocks at scale 1, so one font pixel is 1/40 block times the scale.
	 */
	private static float signScale() {
		return net.travelboy.thedeepforest.DeepForestConfig.SIGN_LABEL_SCALE.get().floatValue();
	}

	/**
	 * Line width in unscaled font pixels: the plaque is 14 pixels (0.875 blocks) wide, so leave a small margin and fit
	 * about 0.8 blocks: 0.8 / (scale / 40) = 32 / scale. At the default scale 0.33 that is 96.
	 */
	private static int signLineWidth(float scale) {
		return Math.max(20, (int) (32 / scale));
	}

	private static void spawnSignLabel(ServerLevel level, BlockPos signPos, Direction facing, List<Component> lines) {
		// lie flat on the plaque: its front face is 0.375 blocks behind the block's center (toward the frame),
		// so sit a hair in front of that to avoid flickering
		Direction back = facing.getOpposite();
		double x = signPos.getX() + 0.5 + back.getStepX() * 0.365;
		double z = signPos.getZ() + 0.5 + back.getStepZ() * 0.365;
		MutableComponent text = Component.empty();
		for (int i = 0; i < lines.size(); i++) {
			if (i > 0)
				text.append("\n");
			text.append(lines.get(i));
		}
		// text grows upward from its anchor, so lower the anchor by half the text's height to centre it on the plaque
		// (the plaque spans y 0.25 to 0.75 of the block); a long name may wrap onto more lines (about 6 font pixels a character)
		float scale = signScale();
		int lineWidth = signLineWidth(scale);
		int rows = 0;
		for (Component line : lines)
			rows += Math.max(1, (int) Math.ceil(line.getString().length() * 6.0 / lineWidth));
		double lineHeight = 0.25 * scale;
		double y = signPos.getY() + 0.5 - rows * lineHeight / 2;
		spawn(level, x, y, z, facing, text, TAG, scale, lineWidth);
	}

	/**
	 * In front of one face of the top portal block, in its top half. Portal particles drift up to 0.3 blocks out
	 * from the middle, so the text sits 0.45 out to stay in front of them.
	 */
	private static void spawnSideLabel(ServerLevel level, BlockPos portalTop, Direction face, Component text) {
		double x = portalTop.getX() + 0.5 + face.getStepX() * 0.45;
		double z = portalTop.getZ() + 0.5 + face.getStepZ() * 0.45;
		float scale = net.travelboy.thedeepforest.DeepForestConfig.SIDE_LABEL_SCALE.get().floatValue(); // config sideLabelScale, default 0.5
		spawn(level, x, portalTop.getY() + 0.68, z, face, text, BACK_TAG, scale, Math.max(20, (int) (35 / scale)));
	}

	private static boolean prepareReflection() {
		if (reflectionReady || reflectionFailed)
			return reflectionReady;
		try {
			SET_TEXT = method(Display.TextDisplay.class, "setText", Component.class);
			SET_LINE_WIDTH = method(Display.TextDisplay.class, "setLineWidth", int.class);
			SET_BACKGROUND = method(Display.TextDisplay.class, "setBackgroundColor", int.class);
			SET_FLAGS = method(Display.TextDisplay.class, "setFlags", byte.class);
			SET_BILLBOARD = method(Display.class, "setBillboardConstraints", Display.BillboardConstraints.class);
			SET_TRANSFORMATION = method(Display.class, "setTransformation", Transformation.class);
			SET_VIEW_RANGE = method(Display.class, "setViewRange", float.class);
			reflectionReady = true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			reflectionFailed = true;
			net.travelboy.thedeepforest.TheDeepForestMod.LOGGER.warn("Portal labels disabled: couldn't access text display setters", e);
		}
		return reflectionReady;
	}

	private static Method method(Class<?> owner, String name, Class<?> param) throws ReflectiveOperationException {
		Method m = owner.getDeclaredMethod(name, param);
		m.setAccessible(true);
		return m;
	}

	private static void spawn(ServerLevel level, double x, double y, double z, Direction facing, Component text, String tag, float scale, int lineWidth) {
		if (!prepareReflection())
			return;
		try {
			Display.TextDisplay label = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
			label.setPos(x, y, z);
			label.setYRot(facing.toYRot()); // text faces the same way as the face it's on
			SET_TEXT.invoke(label, text);
			SET_LINE_WIDTH.invoke(label, lineWidth);
			SET_BACKGROUND.invoke(label, 0x00000000);
			SET_FLAGS.invoke(label, (byte) 1); // drop shadow
			SET_BILLBOARD.invoke(label, Display.BillboardConstraints.FIXED);
			SET_TRANSFORMATION.invoke(label, new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
			SET_VIEW_RANGE.invoke(label, 0.4F); // visible from ~25 blocks
			label.addTag(tag);
			level.addFreshEntity(label);
		} catch (ReflectiveOperationException | RuntimeException e) {
			net.travelboy.thedeepforest.TheDeepForestMod.LOGGER.warn("Couldn't create portal label", e);
		}
	}
}
