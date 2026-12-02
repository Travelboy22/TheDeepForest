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

import java.lang.reflect.Method;
import java.util.Optional;

import com.mojang.math.Transformation;
import org.joml.Vector3f;
import org.joml.Quaternionf;

/**
 * Floating text on a portal, made from vanilla text display entities (tagged so we can find them again):
 * <ul>
 * <li>On the Portal Sign: the portal's name.</li>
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
			return tag.equals(TAG) ? (name != null ? 1 : 0) : (split ? 2 : 0);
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
		if (e.name() != null)
			spawnSignLabel(level, topFrame.relative(e.signDir()), e.signDir(), e.name());
		if (e.split()) { // on the top portal block: sign side → Overworld, back side → Nether
			BlockPos portalTop = portalBottom.above();
			spawnSideLabel(level, portalTop, e.signDir(), Component.literal("→ Overworld").withStyle(ChatFormatting.AQUA));
			spawnSideLabel(level, portalTop, e.signDir().getOpposite(), Component.literal("→ Nether").withStyle(ChatFormatting.RED));
		}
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

	private static void spawnSignLabel(ServerLevel level, BlockPos signPos, Direction facing, String name) {
		// lie flat on the plaque: its front face is 0.375 blocks behind the block's center (toward the frame),
		// so sit a hair in front of that to avoid flickering
		Direction back = facing.getOpposite();
		double x = signPos.getX() + 0.5 + back.getStepX() * 0.365;
		double z = signPos.getZ() + 0.5 + back.getStepZ() * 0.365;
		// text grows upward from its anchor; long names wrap to ~11 characters per line, so lower the anchor a bit
		// per line to keep the block of text centred on the plaque
		int lines = Math.max(1, Math.min(3, (name.length() + 10) / 11));
		double y = signPos.getY() + 0.5 - lines * 0.0625;
		spawn(level, x, y, z, facing, Component.literal(name).withStyle(ChatFormatting.GREEN), TAG);
	}

	/**
	 * In front of one face of the top portal block, in its top half. Portal particles drift up to 0.3 blocks out
	 * from the middle, so the text sits 0.45 out to stay in front of them.
	 */
	private static void spawnSideLabel(ServerLevel level, BlockPos portalTop, Direction face, Component text) {
		double x = portalTop.getX() + 0.5 + face.getStepX() * 0.45;
		double z = portalTop.getZ() + 0.5 + face.getStepZ() * 0.45;
		spawn(level, x, portalTop.getY() + 0.68, z, face, text, BACK_TAG);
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

	private static void spawn(ServerLevel level, double x, double y, double z, Direction facing, Component text, String tag) {
		if (!prepareReflection())
			return;
		try {
			Display.TextDisplay label = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
			label.setPos(x, y, z);
			label.setYRot(facing.toYRot()); // text faces the same way as the face it's on
			SET_TEXT.invoke(label, text);
			SET_LINE_WIDTH.invoke(label, 70); // plaque width at half scale
			SET_BACKGROUND.invoke(label, 0x00000000);
			SET_FLAGS.invoke(label, (byte) 1); // drop shadow
			SET_BILLBOARD.invoke(label, Display.BillboardConstraints.FIXED);
			SET_TRANSFORMATION.invoke(label, new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.5F, 0.5F, 0.5F), new Quaternionf()));
			SET_VIEW_RANGE.invoke(label, 0.4F); // visible from ~25 blocks
			label.addTag(tag);
			level.addFreshEntity(label);
		} catch (ReflectiveOperationException | RuntimeException e) {
			net.travelboy.thedeepforest.TheDeepForestMod.LOGGER.warn("Couldn't create portal label", e);
		}
	}
}
