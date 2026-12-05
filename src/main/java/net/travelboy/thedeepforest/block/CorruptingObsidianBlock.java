package net.travelboy.thedeepforest.block;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;
import net.travelboy.thedeepforest.TheDeepForestMod;

import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.Optional;

/**
 * Temporary block that plays the "corrupt and drip" lighting animation: when igniter blocks (block tag
 * the_deep_forest:portal_igniters, obsidian by default) fill a valid portal frame, both become this block, which
 * steps through 8 stages (config corruptionTicksPerStage each, 10 ticks by default, so 4 seconds) and then turns
 * into the Deep Forest portal. If the frame breaks mid-animation it turns back into an igniter block.
 * Lighting is announced to integrations first (DeepForestEvents.portalLit, also a KubeJS event) and can be cancelled.
 */
public class CorruptingObsidianBlock extends Block {
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 7);
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	/** Ticks per animation stage, from the config (default 10 ticks x 8 stages = 4 seconds). */
	public static int ticksPerStage() {
		return net.travelboy.thedeepforest.DeepForestConfig.CORRUPTION_TICKS_PER_STAGE.get();
	}

	/** Near-black ink droplets, about 0.25 blocks across (half the size of vanilla squid ink, which is 0.5). */
	private static final net.minecraft.core.particles.DustParticleOptions INK = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(5 / 255F, 8 / 255F, 6 / 255F), 2.2F);

	public CorruptingObsidianBlock(BlockBehaviour.Properties properties) {
		super(properties.mapColor(MapColor.COLOR_BLACK).strength(-1, 3600000).lightLevel(blockstate -> 2 + blockstate.getValue(STAGE)).noOcclusion().pushReaction(PushReaction.BLOCK).isRedstoneConductor((bs, br, bp) -> false)
				.instrument(NoteBlockInstrument.BASEDRUM));
		this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, 0).setValue(AXIS, Direction.Axis.X));
	}

	/** Thickness in pixels per stage: full block for the crack stages, then squeezing down to the portal's 4px pane. */
	private static final int[] THICKNESS = {16, 16, 14, 12, 10, 8, 6, 4};

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		double t = THICKNESS[state.getValue(STAGE)];
		double a = (16 - t) / 2.0, b = 16 - a;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(0, 0, a, 16, 16, b) : Block.box(a, 0, 0, b, 16, 16);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE, AXIS);
	}

	@Override
	public ItemStack getCloneItemStack(LevelReader world, BlockPos pos, BlockState state) {
		return ItemStack.EMPTY;
	}

	private static boolean isCorruptingOrPortal(BlockState s) {
		return s.is(TheDeepForestModBlocks.CORRUPTING_OBSIDIAN.get()) || s.is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get());
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Direction.Axis axis = state.getValue(AXIS);
		Optional<BlockPos> frame = DeepForestPortalBlock.findFrame(level, pos, axis, CorruptingObsidianBlock::isCorruptingOrPortal);
		if (frame.isEmpty()) {
			// frame was broken mid-animation: go back to an igniter block (obsidian by default)
			level.setBlock(pos, net.travelboy.thedeepforest.init.TheDeepForestModTags.igniterBlock().defaultBlockState(), 3);
			return;
		}
		boolean isBottom = frame.get().equals(pos);
		int stage = state.getValue(STAGE);

		// dark ink dripping down the face, with a few green glints
		level.sendParticles(INK, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 2 + stage, 0.35, 0.1, 0.35, 0.01);
		if (stage >= 3)
			level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stage - 1, 0.4, 0.45, 0.4, 0.0);

		if (stage < 7) {
			level.setBlock(pos, state.setValue(STAGE, stage + 1), 2);
			if (isBottom)
				level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 1.0F, 0.6F + stage * 0.05F);
			level.scheduleTick(pos, this, ticksPerStage());
		} else {
			level.setBlock(pos, TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get().defaultBlockState().setValue(DeepForestPortalBlock.AXIS, axis), 18);
			if (isBottom) {
				net.travelboy.thedeepforest.custom.PortalRegistry.get(level.getServer()).ensure(DeepForestPortalBlock.dimId(level), pos);
				level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.5F);
				level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 30, 0.3, 0.8, 0.3, 0.02);
			}
		}
	}

	/** Called when an igniter block is placed: lights the portal if it completes a 1x2 igniter fill inside a valid frame. */
	public static void tryIgnite(ServerLevel level, BlockPos placed, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity placer) {
		for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
			Optional<BlockPos> frame = DeepForestPortalBlock.findFrame(level, placed, axis, s -> s.is(net.travelboy.thedeepforest.init.TheDeepForestModTags.PORTAL_IGNITERS));
			if (frame.isPresent()) {
				BlockPos bottom = frame.get();
				if (!net.travelboy.thedeepforest.api.DeepForestEvents.firePortalLit(level, bottom, axis, placer))
					return; // a script or another mod said no
				BlockState corrupting = TheDeepForestModBlocks.CORRUPTING_OBSIDIAN.get().defaultBlockState().setValue(AXIS, axis);
				level.setBlock(bottom, corrupting, 3);
				level.setBlock(bottom.above(), corrupting, 3);
				level.scheduleTick(bottom, corrupting.getBlock(), ticksPerStage());
				level.scheduleTick(bottom.above(), corrupting.getBlock(), ticksPerStage());
				level.playSound(null, bottom, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1.2F, 0.5F);
				return;
			}
		}
	}

	/** Watches for igniter blocks placed by players (or other entities) and tries to light a portal with them. */
	@EventBusSubscriber(modid = TheDeepForestMod.MODID)
	public static class Ignition {
		@SubscribeEvent
		public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
			if (event.getLevel() instanceof ServerLevel level && event.getPlacedBlock().is(net.travelboy.thedeepforest.init.TheDeepForestModTags.PORTAL_IGNITERS)) {
				BlockPos pos = event.getPos().immutable();
				net.minecraft.world.entity.Entity placer = event.getEntity();
				// wait a tick so the placement has fully finished before swapping blocks
				// (the work queue outlives a singleplayer world, so skip it if this level's server has since stopped)
				TheDeepForestMod.queueServerWork(1, () -> {
					if (level.getServer().isRunning() && level.getServer().getLevel(level.dimension()) == level)
						tryIgnite(level, pos, placer);
				});
			}
		}
	}
}
