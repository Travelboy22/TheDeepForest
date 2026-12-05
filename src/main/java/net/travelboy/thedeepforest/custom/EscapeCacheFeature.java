package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * Feature "the_deep_forest:escape_cache": a small open deepwood shelter with a hanging lantern, so it can be
 * spotted in the endless night, and a chest holding what a stranded player needs to build a portal home
 * (loot table the_deep_forest:chests/escape_cache: Compressed Xylem and obsidian, plus a few supplies).
 * Cobblestone for the furnace comes from the stone layer at the bottom of the dimension.
 */
public class EscapeCacheFeature extends Feature<NoneFeatureConfiguration> {
	public static final EscapeCacheFeature INSTANCE = new EscapeCacheFeature();
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "chests/escape_cache"));
	private static final int R = 2; // 5x5 footprint
	private static final int HEIGHT = 3; // posts are 3 logs tall, roof on top

	public EscapeCacheFeature() {
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		BlockPos origin = context.origin();
		int floorY = groundY(level, origin.getX(), origin.getY() + 8, origin.getZ());
		// only on fairly flat, dry ground
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int dx = -R; dx <= R; dx += R) {
			for (int dz = -R; dz <= R; dz += R) {
				int y = groundY(level, origin.getX() + dx, origin.getY() + 8, origin.getZ() + dz);
				min = Math.min(min, y);
				max = Math.max(max, y);
				if (!level.getFluidState(new BlockPos(origin.getX() + dx, y + 1, origin.getZ() + dz)).isEmpty())
					return false;
			}
		}
		if (max - min > 2 || floorY < level.getMinBuildHeight() + 2)
			return false;

		BlockState planks = TheDeepForestModBlocks.DEEPWOOD_PLANKS.get().defaultBlockState();
		BlockState log = TheDeepForestModBlocks.DEEPWOOD_LOG.get().defaultBlockState();
		if (log.hasProperty(RotatedPillarBlock.AXIS))
			log = log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
		BlockState leaves = TheDeepForestModBlocks.DEEPWOOD_LEAVES.get().defaultBlockState();
		if (leaves.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT))
			leaves = leaves.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);

		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				int x = origin.getX() + dx, z = origin.getZ() + dz;
				boolean corner = Math.abs(dx) == R && Math.abs(dz) == R;
				// fill any gap under the floor so the shelter never floats
				for (int y = floorY - 1; y > level.getMinBuildHeight() + 1; y--) {
					p.set(x, y, z);
					BlockState below = level.getBlockState(p);
					if (below.isSolid() && !below.is(BlockTags.LEAVES))
						break;
					level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
				}
				level.setBlock(p.set(x, floorY, z), planks, 2);
				for (int y = 1; y <= HEIGHT; y++)
					level.setBlock(p.set(x, floorY + y, z), corner ? log : Blocks.AIR.defaultBlockState(), 2);
				boolean edge = Math.abs(dx) == R || Math.abs(dz) == R;
				level.setBlock(p.set(x, floorY + HEIGHT + 1, z), edge && !corner ? leaves : planks, 2);
				// clear leaves or grass above the roof
				for (int y = HEIGHT + 2; y <= HEIGHT + 3; y++) {
					p.set(x, floorY + y, z);
					if (level.getBlockState(p).is(BlockTags.LEAVES) || level.getBlockState(p).canBeReplaced())
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}

		// chest in the middle, a crafting table beside it, a lantern hanging from the roof
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
		BlockPos chestPos = new BlockPos(origin.getX(), floorY + 1, origin.getZ());
		level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
		RandomizableContainer.setBlockEntityLootTable(level, random, chestPos, LOOT);
		level.setBlock(chestPos.relative(facing.getClockWise()), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
		level.setBlock(new BlockPos(origin.getX(), floorY + HEIGHT, origin.getZ()), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
		return true;
	}

	/** Top solid ground block (not leaves or logs) at or below startY. Works both during worldgen and with /place. */
	private static int groundY(WorldGenLevel level, int x, int startY, int z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(startY, level.getMaxBuildHeight() - 1), z);
		while (p.getY() > level.getMinBuildHeight()) {
			BlockState s = level.getBlockState(p);
			if (s.blocksMotion() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS))
				return p.getY();
			p.move(Direction.DOWN);
		}
		return level.getMinBuildHeight();
	}

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.FEATURE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "escape_cache"), () -> INSTANCE);
		}
	}
}
