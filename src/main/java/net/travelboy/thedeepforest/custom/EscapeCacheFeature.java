package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.travelboy.thedeepforest.DeepForestConfig;
import net.travelboy.thedeepforest.api.DeepForestEvents;

/**
 * Feature "the_deep_forest:escape_cache": a small lantern-lit camp, so it can be spotted in the endless night, with a
 * chest holding what a stranded player needs to build a portal home (loot table the_deep_forest:chests/escape_cache:
 * Compressed Xylem and obsidian, plus a few supplies). Ten styles, each turned to a random direction.
 * Cobblestone for the furnace comes from the stone layer at the bottom of the dimension.
 *
 * Data: the configured feature JSON (worldgen/configured_feature/escape_cache.json) may list "styles" (which of the
 * ten styles can generate, default all) and "loot_table" (the chest's loot table); see {@link Config}.
 * Before a camp is built it is offered to integrations (DeepForestEvents.campGenerate / the KubeJS campGenerate
 * event), which may change its style and loot table or cancel it.
 *
 * Placement modifier "the_deep_forest:escape_cache_grid" keeps them rare: the world is split into regions of
 * campRegionSize x campRegionSize chunks (config, default 16 = 256 x 256 blocks) and only one chunk per region,
 * picked from the world seed, gets a camp. With the defaults the nearest camp is usually 100 to 200 blocks away.
 * Config generateCamps turns camps off.
 */
public class EscapeCacheFeature extends Feature<EscapeCacheFeature.Config> {
	public static final EscapeCacheFeature INSTANCE = new EscapeCacheFeature();
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "chests/escape_cache"));
	private static final int SALT = 74_219_031;
	private static final int R = 3; // the cleared footprint is 7x7

	/**
	 * The feature's JSON config. Both fields are optional:
	 * "styles": names from {@link DeepForestEvents.CampStyles#ALL} (unknown names are skipped; an empty list means no camps);
	 * "loot_table": the chest's loot table, default the_deep_forest:chests/escape_cache.
	 */
	public record Config(List<String> styles, ResourceKey<LootTable> lootTable) implements FeatureConfiguration {
		public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.listOf().optionalFieldOf("styles", DeepForestEvents.CampStyles.ALL).forGetter(Config::styles),
				ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("loot_table", LOOT).forGetter(Config::lootTable)
		).apply(i, (styles, loot) -> new Config(styles.stream().filter(DeepForestEvents.CampStyles.ALL::contains).toList(), loot)));
	}

	public EscapeCacheFeature() {
		super(Config.CODEC);
	}

	/** True for the one chunk per region that gets a camp (region size and spread from the config). */
	public static boolean isCampChunk(long seed, int chunkX, int chunkZ) {
		int region = DeepForestConfig.CAMP_REGION_SIZE.get(), spread = DeepForestConfig.campSpread();
		int rx = Math.floorDiv(chunkX, region), rz = Math.floorDiv(chunkZ, region);
		WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(0L));
		r.setLargeFeatureWithSalt(seed, rx, rz, SALT);
		return chunkX == rx * region + r.nextInt(spread) && chunkZ == rz * region + r.nextInt(spread);
	}

	@Override
	public boolean place(FeaturePlaceContext<Config> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		BlockPos origin = context.origin();
		List<String> styles = context.config().styles();
		if (styles.isEmpty())
			return false;
		// try a few spots around the origin until one is flat, dry ground
		for (int attempt = 0; attempt < 12; attempt++) {
			int x = origin.getX() + (attempt == 0 ? 0 : random.nextInt(9) - 4);
			int z = origin.getZ() + (attempt == 0 ? 0 : random.nextInt(9) - 4);
			int floorY = suitableFloor(level, x, z);
			if (floorY != Integer.MIN_VALUE) {
				BlockPos pos = new BlockPos(x, floorY, z);
				String style = styles.get(random.nextInt(styles.size()));
				ResourceKey<LootTable> loot = context.config().lootTable();
				DeepForestEvents.CampGenerate event = DeepForestEvents.fireCampGenerate(level, pos, styles, style, loot);
				if (event != null) {
					if (event.isCancelled())
						return false;
					style = event.getStyle();
					loot = event.getLootTable();
				}
				new Builder(level, random, pos, random.nextInt(4), loot).build(style);
				return true;
			}
		}
		return false;
	}

	private static int suitableFloor(WorldGenLevel level, int x, int z) {
		int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
		for (int dx = -R; dx <= R; dx += R) {
			for (int dz = -R; dz <= R; dz += R) {
				int y = groundY(level, x + dx, z + dz);
				if (!level.getFluidState(new BlockPos(x + dx, y + 1, z + dz)).isEmpty())
					return Integer.MIN_VALUE;
				min = Math.min(min, y);
				max = Math.max(max, y);
			}
		}
		int floorY = groundY(level, x, z);
		if (max - min > 2 || floorY < level.getMinBuildHeight() + 3)
			return Integer.MIN_VALUE;
		return floorY;
	}

	/** Top solid ground block (not leaves or logs). Works both during worldgen and with /place. */
	private static int groundY(WorldGenLevel level, int x, int z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Math.min(80, level.getMaxBuildHeight() - 1), z);
		while (p.getY() > level.getMinBuildHeight()) {
			BlockState s = level.getBlockState(p);
			if (s.blocksMotion() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS))
				return p.getY();
			p.move(Direction.DOWN);
		}
		return level.getMinBuildHeight();
	}

	/** Builds in local coordinates: u to the right, v to the back, y up from the floor; the entrance faces local north. */
	private static final class Builder {
		private final WorldGenLevel level;
		private final RandomSource random;
		private final BlockPos base;
		private final int rot;
		private final ResourceKey<LootTable> loot;
		private final BlockState planks, log, logX, logZ, leaves, stairs, slab, cobble, mossy;

		Builder(WorldGenLevel level, RandomSource random, BlockPos base, int rot, ResourceKey<LootTable> loot) {
			this.level = level;
			this.random = random;
			this.base = base;
			this.rot = rot;
			this.loot = loot;
			planks = TheDeepForestModBlocks.DEEPWOOD_PLANKS.get().defaultBlockState();
			BlockState l = TheDeepForestModBlocks.DEEPWOOD_LOG.get().defaultBlockState();
			boolean axis = l.hasProperty(RotatedPillarBlock.AXIS);
			log = axis ? l.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y) : l;
			logX = axis ? l.setValue(RotatedPillarBlock.AXIS, rotate(Direction.EAST).getAxis()) : l;
			logZ = axis ? l.setValue(RotatedPillarBlock.AXIS, rotate(Direction.SOUTH).getAxis()) : l;
			BlockState lv = TheDeepForestModBlocks.DEEPWOOD_LEAVES.get().defaultBlockState();
			leaves = lv.hasProperty(LeavesBlock.PERSISTENT) ? lv.setValue(LeavesBlock.PERSISTENT, true) : lv;
			stairs = Blocks.DARK_OAK_STAIRS.defaultBlockState();
			slab = Blocks.DARK_OAK_SLAB.defaultBlockState();
			cobble = Blocks.COBBLESTONE.defaultBlockState();
			mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		}

		private Direction rotate(Direction d) {
			for (int i = 0; i < rot; i++)
				d = d.getClockWise();
			return d;
		}

		private BlockPos at(int u, int y, int v) {
			Direction east = rotate(Direction.EAST), south = rotate(Direction.SOUTH);
			return base.offset(east.getStepX() * u + south.getStepX() * v, y, east.getStepZ() * u + south.getStepZ() * v);
		}

		private void put(int u, int y, int v, BlockState s) {
			level.setBlock(at(u, y, v), s, 2);
		}

		private void fill(int u1, int y1, int v1, int u2, int y2, int v2, BlockState s) {
			for (int u = Math.min(u1, u2); u <= Math.max(u1, u2); u++)
				for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
					for (int v = Math.min(v1, v2); v <= Math.max(v1, v2); v++)
						put(u, y, v, s);
		}

		private BlockState stair(Direction localFacing, boolean top) {
			return stairs.setValue(StairBlock.FACING, rotate(localFacing)).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
		}

		private BlockState stone() {
			return random.nextInt(3) == 0 ? mossy : cobble;
		}

		private void chest(int u, int y, int v) {
			put(u, y, v, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, rotate(Direction.NORTH)));
			RandomizableContainer.setBlockEntityLootTable(level, random, at(u, y, v), loot);
		}

		private void table(int u, int y, int v) {
			put(u, y, v, Blocks.CRAFTING_TABLE.defaultBlockState());
		}

		private void lantern(int u, int y, int v, boolean hanging) {
			put(u, y, v, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
		}

		/** Levels a 7x7 clearing: ground filled in underneath, grass on top, plants and leaves above removed. */
		private void clearing() {
			for (int u = -R; u <= R; u++) {
				for (int v = -R; v <= R; v++) {
					for (int y = -1; y > -8; y--) {
						BlockPos p = at(u, y, v);
						BlockState s = level.getBlockState(p);
						if (s.blocksMotion() && !s.is(BlockTags.LEAVES))
							break;
						level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
					}
					put(u, 0, v, Blocks.GRASS_BLOCK.defaultBlockState());
					for (int y = 1; y <= 8; y++) {
						BlockPos p = at(u, y, v);
						BlockState s = level.getBlockState(p);
						if (!s.isAir() && (s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.LOGS)))
							level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}

		/** Clears the ground and builds the named style (one of DeepForestEvents.CampStyles.ALL). */
		void build(String style) {
			clearing();
			switch (style) {
				case "pavilion" -> pavilion();
				case "cabin" -> cabin(false);
				case "ruined_cabin" -> cabin(true);
				case "lean_to" -> leanTo();
				case "stone_hut" -> stoneHut();
				case "campfire" -> campfire();
				case "platform" -> platform();
				case "tent" -> tent();
				case "hollow_log" -> hollowLog();
				default -> wayshrine();
			}
		}

		/** The original open shelter: four log posts, plank roof with a leafy fringe, hanging lantern. */
		private void pavilion() {
			fill(-2, 0, -2, 2, 0, 2, planks);
			for (int u : new int[] {-2, 2})
				for (int v : new int[] {-2, 2})
					fill(u, 1, v, u, 3, v, log);
			for (int u = -2; u <= 2; u++)
				for (int v = -2; v <= 2; v++)
					put(u, 4, v, (Math.abs(u) == 2) != (Math.abs(v) == 2) ? leaves : planks);
			chest(0, 1, 0);
			table(1, 1, 0);
			lantern(0, 3, 0, true);
		}

		/** A closed plank cabin with a doorway and windows; the ruined version has holes and a mossy floor. */
		private void cabin(boolean ruined) {
			fill(-2, 0, -2, 2, 0, 2, planks);
			for (int u = -2; u <= 2; u++)
				for (int v = -2; v <= 2; v++) {
					boolean edge = Math.abs(u) == 2 || Math.abs(v) == 2;
					boolean corner = Math.abs(u) == 2 && Math.abs(v) == 2;
					if (edge)
						fill(u, 1, v, u, 3, v, corner ? log : planks);
					put(u, 4, v, planks);
				}
			fill(0, 1, -2, 0, 2, -2, Blocks.AIR.defaultBlockState()); // doorway
			put(-2, 2, 0, Blocks.AIR.defaultBlockState()); // windows
			put(2, 2, 0, Blocks.AIR.defaultBlockState());
			chest(1, 1, 1);
			table(-1, 1, 1);
			if (ruined) {
				for (int u = -2; u <= 2; u++)
					for (int v = -2; v <= 2; v++) {
						if (random.nextInt(3) == 0)
							put(u, 4, v, Blocks.AIR.defaultBlockState());
						if (Math.abs(u) == 2 || Math.abs(v) == 2)
							for (int y = 2; y <= 3; y++)
								if (random.nextInt(4) == 0 && !(Math.abs(u) == 2 && Math.abs(v) == 2))
									put(u, y, v, Blocks.AIR.defaultBlockState());
						if (random.nextInt(3) == 0 && Math.abs(u) < 2 && Math.abs(v) < 2 && !(u == 1 && v == 1) && !(u == -1 && v == 1))
							put(u, 0, v, mossy);
					}
				lantern(-1, 1, -1, false);
				lantern(0, 5, 0, false);
				put(0, 4, 0, planks);
			} else {
				lantern(0, 3, 0, true);
				lantern(0, 5, 0, false);
			}
		}

		/** A lean-to: tall posts at the front, short at the back, a sloping stair roof. */
		private void leanTo() {
			fill(-2, 1, -1, -2, 3, -1, log);
			fill(2, 1, -1, 2, 3, -1, log);
			fill(-2, 1, 1, -2, 2, 1, log);
			fill(2, 1, 1, 2, 2, 1, log);
			for (int u = -2; u <= 2; u++) {
				put(u, 4, -2, slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
				put(u, 4, -1, planks);
				put(u, 3, 0, stair(Direction.NORTH, false));
				put(u, 3, 1, planks);
				put(u, 2, 2, stair(Direction.NORTH, false));
			}
			chest(0, 1, 1);
			table(1, 1, 1);
			lantern(0, 3, -1, true);
		}

		/** A small hut of cobblestone and mossy cobblestone with a slab roof. */
		private void stoneHut() {
			fill(-2, 0, -2, 2, 0, 2, cobble);
			for (int u = -2; u <= 2; u++)
				for (int v = -2; v <= 2; v++) {
					if (Math.abs(u) == 2 || Math.abs(v) == 2)
						for (int y = 1; y <= 3; y++)
							put(u, y, v, stone());
					put(u, 4, v, slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
				}
			fill(0, 1, -2, 0, 2, -2, Blocks.AIR.defaultBlockState());
			put(-2, 2, 0, Blocks.AIR.defaultBlockState());
			chest(-1, 1, 1);
			table(1, 1, 1);
			lantern(1, 1, -1, false);
			lantern(0, 5, 0, false);
		}

		/** An open camp: a lit campfire with log benches, a lantern on a post. */
		private void campfire() {
			fill(-1, 0, -1, 1, 0, 1, Blocks.COARSE_DIRT.defaultBlockState());
			put(0, 0, 0, cobble);
			put(0, 1, 0, Blocks.CAMPFIRE.defaultBlockState());
			fill(-2, 1, -1, -2, 1, 1, logZ);
			fill(2, 1, -1, 2, 1, 1, logZ);
			fill(-1, 1, -2, 1, 1, -2, logX);
			chest(0, 1, 2);
			table(1, 1, 2);
			put(-2, 1, 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
			put(-2, 2, 2, Blocks.DARK_OAK_FENCE.defaultBlockState());
			lantern(-2, 3, 2, false);
		}

		/** A raised lookout platform on log stilts, reached by a ladder. */
		private void platform() {
			for (int u : new int[] {-2, 2})
				for (int v : new int[] {-2, 2})
					fill(u, 1, v, u, 3, v, log);
			fill(0, 1, -2, 0, 3, -2, log);
			fill(-2, 4, -2, 2, 4, 2, planks);
			for (int y = 1; y <= 4; y++)
				put(0, y, -3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, rotate(Direction.NORTH)));
			for (int u = -2; u <= 2; u++)
				for (int v = -2; v <= 2; v++)
					if ((Math.abs(u) == 2 || Math.abs(v) == 2) && !(u == 0 && v == -2))
						put(u, 5, v, Blocks.DARK_OAK_FENCE.defaultBlockState());
			chest(1, 5, 1);
			table(-1, 5, 1);
			lantern(2, 6, 2, false);
			lantern(-2, 6, -2, false);
		}

		/** An A-frame tent of dark oak stairs with a plank back wall. */
		private void tent() {
			for (int v = -2; v <= 2; v++) {
				put(-2, 1, v, stair(Direction.EAST, false));
				put(-1, 2, v, stair(Direction.EAST, false));
				put(0, 3, v, planks);
				put(1, 2, v, stair(Direction.WEST, false));
				put(2, 1, v, stair(Direction.WEST, false));
			}
			fill(-1, 1, 2, 1, 1, 2, planks);
			put(0, 2, 2, planks);
			chest(0, 1, 1);
			table(-1, 1, 1);
			lantern(0, 2, -1, true);
			put(2, 1, -3, Blocks.DARK_OAK_FENCE.defaultBlockState());
			lantern(2, 2, -3, false);
		}

		/** A huge fallen deepwood log, hollowed out, with moss of leaves on top. */
		private void hollowLog() {
			for (int v = -2; v <= 2; v++)
				for (int u = -2; u <= 2; u++)
					for (int y = 0; y <= 4; y++) {
						boolean shell = Math.abs(u) == 2 || y == 0 || y == 4;
						boolean cornerCut = Math.abs(u) == 2 && (y == 0 || y == 4);
						if (shell && !cornerCut)
							put(u, y, v, logZ);
					}
			for (int v = -2; v <= 2; v++)
				for (int u = -1; u <= 1; u++)
					if (random.nextInt(2) == 0)
						put(u, 5, v, leaves);
			chest(0, 1, 1);
			table(-1, 1, 1);
			lantern(0, 3, 0, true);
			lantern(1, 5, 0, false);
		}

		/** A wayside shrine: a stone plinth with a tall log pillar and lantern, black tulips around it. */
		private void wayshrine() {
			for (int u = -1; u <= 1; u++)
				for (int v = -1; v <= 1; v++)
					put(u, 1, v, stone());
			fill(0, 2, 0, 0, 5, 0, log);
			lantern(0, 6, 0, false);
			for (Direction d : new Direction[] {Direction.EAST, Direction.WEST, Direction.SOUTH})
				put(d.getStepX(), 2, d.getStepZ(), Blocks.TORCH.defaultBlockState());
			chest(0, 1, -2);
			table(1, 1, -2);
			int[][] tulips = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}, {-2, 2}, {2, 2}};
			for (int[] t : tulips)
				put(t[0], 1, t[1], TheDeepForestModBlocks.BLACK_TULIP.get().defaultBlockState());
		}
	}

	/** Placement modifier: lets a chunk through only if camps are on (config generateCamps) and it is its region's camp chunk. */
	public static class Grid extends PlacementModifier {
		public static final Grid GRID = new Grid();
		public static final MapCodec<Grid> CODEC = MapCodec.unit(() -> GRID);
		public static final PlacementModifierType<Grid> TYPE = () -> CODEC;

		@Override
		public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
			ChunkPos chunk = new ChunkPos(pos);
			return DeepForestConfig.GENERATE_CAMPS.get() && isCampChunk(context.getLevel().getSeed(), chunk.x, chunk.z) ? Stream.of(pos) : Stream.empty();
		}

		@Override
		public PlacementModifierType<?> type() {
			return TYPE;
		}
	}

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.FEATURE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "escape_cache"), () -> INSTANCE);
			event.register(Registries.PLACEMENT_MODIFIER_TYPE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "escape_cache_grid"), () -> Grid.TYPE);
			event.register(Registries.PLACEMENT_MODIFIER_TYPE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "config_rarity"), () -> ConfigRarityFilter.TYPE);
		}
	}
}
