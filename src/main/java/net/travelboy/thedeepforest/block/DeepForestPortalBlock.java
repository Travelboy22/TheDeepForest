package net.travelboy.thedeepforest.block;

import net.travelboy.thedeepforest.init.TheDeepForestModTabs;
import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.function.Predicate;
import java.util.Optional;
import java.util.Map;
import java.util.Comparator;

import com.google.common.collect.ImmutableSet;

/**
 * Deep Forest portal: a fixed 1 wide x 2 tall portal inside a 6-block frame (block tag the_deep_forest:portal_frame,
 * Burnt Compressed Xylem by default). Overworld/Nether -> Deep Forest, Deep Forest -> Overworld or Nether (chosen on
 * the Portal Sign, or both with split sides). Coordinates scale by the dimension types' coordinate_scale
 * (Deep Forest = 64, so 1 block there = 64 in the Overworld = 8 in the Nether).
 *
 * Travel uses vanilla's 1.21 portal API ({@link Portal}): vanilla counts the charge-up time and calls
 * {@link #getPortalDestination}, which picks the destination in this order: Portal Sign link, remembered travel
 * partner, closest existing portal near the scaled position, or a newly built portal. Portal names, links and
 * partners live in {@link net.travelboy.thedeepforest.custom.PortalRegistry}. The destination is then offered to
 * integrations (DeepForestEvents.portalTravel / the KubeJS portalTravel event), which may change or cancel it.
 */
public class DeepForestPortalBlock extends Block implements Portal {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(Direction.Axis.X, Block.box(0, 0, 6, 16, 16, 10), Direction.Axis.Z, Block.box(6, 0, 0, 10, 16, 16));

	public static final ResourceKey<Level> DEEP_FOREST = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "the_deep_forest_dimension"));
	public static final ResourceLocation POI_ID = ResourceLocation.fromNamespaceAndPath("the_deep_forest", "deep_forest_portal");
	public static final ResourceKey<PoiType> POI_KEY = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, POI_ID);

	public DeepForestPortalBlock(BlockBehaviour.Properties properties) {
		super(properties.sound(SoundType.GLASS).strength(-1, 3600000).lightLevel(blockstate -> 11).noCollission().pushReaction(PushReaction.BLOCK).isRedstoneConductor((bs, br, bp) -> false));
		this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(AXIS));
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter reader, BlockPos pos) {
		return true;
	}

	@Override
	public int getLightBlock(BlockState state, BlockGetter worldIn, BlockPos pos) {
		return 0;
	}

	@Override
	public ItemStack getCloneItemStack(LevelReader world, BlockPos pos, BlockState state) {
		return ItemStack.EMPTY;
	}

	@Override
	public BlockState rotate(BlockState state, Rotation rotation) {
		if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)
			return state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
		return state;
	}

	// ------------------------------------------------------------------ frame helpers (shared with CorruptingObsidianBlock)

	/** A frame block is anything in the block tag the_deep_forest:portal_frame. */
	public static boolean isFrame(BlockGetter level, BlockPos pos) {
		return level.getBlockState(pos).is(net.travelboy.thedeepforest.init.TheDeepForestModTags.PORTAL_FRAME);
	}

	/** True when bottom and bottom.above() match the interior predicate and all 6 frame blocks are in place. */
	public static boolean isValidFrame(BlockGetter level, BlockPos bottom, Direction.Axis axis, Predicate<BlockState> interior) {
		Direction side = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		BlockPos top = bottom.above();
		return interior.test(level.getBlockState(bottom)) && interior.test(level.getBlockState(top)) && isFrame(level, bottom.below()) && isFrame(level, top.above()) && isFrame(level, bottom.relative(side))
				&& isFrame(level, bottom.relative(side.getOpposite())) && isFrame(level, top.relative(side)) && isFrame(level, top.relative(side.getOpposite()));
	}

	/** Finds the bottom interior block of a valid frame that contains pos (pos may be the bottom or top block). */
	public static Optional<BlockPos> findFrame(BlockGetter level, BlockPos pos, Direction.Axis axis, Predicate<BlockState> interior) {
		if (isValidFrame(level, pos, axis, interior))
			return Optional.of(pos);
		if (isValidFrame(level, pos.below(), axis, interior))
			return Optional.of(pos.below());
		return Optional.empty();
	}

	private static boolean isPortalOrCorrupting(BlockState s) {
		return s.is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get()) || s.is(TheDeepForestModBlocks.CORRUPTING_OBSIDIAN.get());
	}

	// ------------------------------------------------------------------ breaking when the frame is broken

	@Override
	public BlockState updateShape(BlockState state, Direction directionToNeighbour, BlockState neighbourState, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
		if (findFrame(level, pos, state.getValue(AXIS), DeepForestPortalBlock::isPortalOrCorrupting).isEmpty())
			return Blocks.AIR.defaultBlockState();
		return super.updateShape(state, directionToNeighbour, neighbourState, level, pos, neighbourPos);
	}

	// ------------------------------------------------------------------ teleporting

	@Override
	public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (entity.canUsePortal(false))
			entity.setAsInsidePortal(this, pos);
	}

	/** Charge-up time for players: config chargeTicks, or the vanilla Nether portal game rules when it is -1. Other entities go at once. */
	@Override
	public int getPortalTransitionTime(ServerLevel level, Entity entity) {
		if (!(entity instanceof Player player))
			return 0;
		int configured = net.travelboy.thedeepforest.DeepForestConfig.PORTAL_CHARGE_TICKS.get();
		if (configured >= 0)
			return configured;
		return Math.max(0, level.getGameRules().getInt(player.getAbilities().invulnerable ? GameRules.RULE_PLAYERS_NETHER_PORTAL_CREATIVE_DELAY : GameRules.RULE_PLAYERS_NETHER_PORTAL_DEFAULT_DELAY));
	}

	@Override
	public Portal.Transition getLocalTransition() {
		return Portal.Transition.CONFUSION;
	}

	// ------------------------------------------------------------------ portal identity helpers (shared with the Portal Sign)

	/** The bottom portal block of the portal that contains pos. Portals are keyed by this position. */
	public static BlockPos bottomOf(BlockGetter level, BlockPos pos) {
		BlockPos p = pos;
		while (level.getBlockState(p.below()).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get()))
			p = p.below();
		return p.immutable();
	}

	public static String dimId(Level level) {
		return level.dimension().location().toString();
	}

	public static ResourceKey<Level> levelKey(String id) {
		return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(id));
	}

	/** Where a portal leads when it isn't linked: Deep Forest portals follow their Overworld/Nether toggle, all others lead to the Deep Forest. */
	public static ResourceKey<Level> normalDestination(Level current, net.travelboy.thedeepforest.custom.PortalRegistry.Entry info) {
		if (current.dimension() == DEEP_FOREST)
			return info.toNether ? Level.NETHER : Level.OVERWORLD;
		return DEEP_FOREST;
	}

	/** How far around the matching spot to look for an existing portal (in destination blocks), from the config. */
	public static int searchRadius(ResourceKey<Level> dest) {
		if (dest == Level.OVERWORLD)
			return net.travelboy.thedeepforest.DeepForestConfig.SEARCH_RADIUS_OVERWORLD.get();
		if (dest == Level.NETHER)
			return net.travelboy.thedeepforest.DeepForestConfig.SEARCH_RADIUS_NETHER.get();
		return net.travelboy.thedeepforest.DeepForestConfig.SEARCH_RADIUS_DEEP_FOREST.get();
	}

	/**
	 * Called by vanilla once the charge-up is done. Works out the destination, lets integrations change or cancel it
	 * (returning null cancels the trip), and applies the configured cooldown after arrival.
	 */
	@Override
	public DimensionTransition getPortalDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
		DimensionTransition transition = findDestination(currentLevel, entity, portalEntryPos);
		if (transition == null)
			return null;
		BlockPos from = bottomOf(currentLevel, portalEntryPos);
		BlockPos arrivalPortal = BlockPos.containing(transition.pos());
		BlockPos toPortal = transition.newLevel().getBlockState(arrivalPortal).is(this) ? bottomOf(transition.newLevel(), arrivalPortal) : null;
		net.travelboy.thedeepforest.api.DeepForestEvents.PortalTravel event = net.travelboy.thedeepforest.api.DeepForestEvents.firePortalTravel(entity, currentLevel, from, transition.newLevel(), transition.pos(), toPortal);
		if (event != null) {
			if (event.isCancelled())
				return null;
			if (event.isChanged()) {
				BlockPos ticket = BlockPos.containing(event.getToPos());
				transition = new DimensionTransition(event.getToLevel(), event.getToPos(), transition.speed(), transition.yRot(), transition.xRot(),
						DimensionTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(ticket)));
			}
		}
		int cooldown = net.travelboy.thedeepforest.DeepForestConfig.PORTAL_COOLDOWN_TICKS.get();
		if (cooldown >= 0) // vanilla sets its own cooldown before teleporting; this runs after arrival, so it wins
			transition = new DimensionTransition(transition.newLevel(), transition.pos(), transition.speed(), transition.yRot(), transition.xRot(), transition.missingRespawnBlock(),
					transition.postDimensionTransition().then(e -> e.setPortalCooldown(cooldown)));
		return transition;
	}

	/** The mod's own destination logic (link, partner, nearest portal, new portal), before integrations get a say. */
	private DimensionTransition findDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
		net.minecraft.server.MinecraftServer server = currentLevel.getServer();
		net.travelboy.thedeepforest.custom.PortalRegistry registry = net.travelboy.thedeepforest.custom.PortalRegistry.get(server);
		net.travelboy.thedeepforest.custom.PortalRegistry.Entry info = registry.ensure(dimId(currentLevel), bottomOf(currentLevel, portalEntryPos));
		Direction.Axis srcAxis = currentLevel.getBlockState(portalEntryPos).getOptionalValue(AXIS).orElse(Direction.Axis.X);

		// Which dimension? Split sides: a Deep Forest portal with a sign AND travel partners in both the Overworld and
		// the Nether sends you to the Overworld from the sign side and to the Nether from the back. Otherwise the
		// Overworld/Nether toggle decides (and portals outside the Deep Forest always lead to the Deep Forest).
		boolean split = isSplit(currentLevel, info);
		ResourceKey<Level> destKey;
		if (split)
			destKey = enteredFromSignSide(currentLevel, info.pos, entity) ? Level.OVERWORLD : Level.NETHER;
		else
			destKey = normalDestination(currentLevel, info);
		String destId = destKey.location().toString();

		// 1) a link set from the Portal Sign wins (in split mode only on its own dimension's side), as long as it exists
		if (info.hasLink() && (!split || info.linkDim.get().equals(destId))) {
			ServerLevel linkLevel = server.getLevel(levelKey(info.linkDim.get()));
			BlockPos linkPos = info.linkPos.get();
			if (linkLevel != null && linkLevel != currentLevel && linkLevel.getBlockState(linkPos).is(this)) {
				Direction.Axis dstAxis = linkLevel.getBlockState(linkPos).getValue(AXIS);
				return transitionTo(linkLevel, linkPos, srcAxis, dstAxis, entity, DimensionTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(linkPos)));
			}
			info.clearLink(); // linked portal was destroyed: fall back to normal behaviour
			registry.setDirty();
		}

		// 2) normal behaviour
		ServerLevel newLevel = server.getLevel(destKey);
		if (newLevel == null)
			return null;

		// 2a) travel partner in that dimension: the portal this one was connected to on an earlier trip. With the 64x
		// scale a few blocks of drift in the Deep Forest is hundreds of Overworld blocks, so without this, round trips
		// could miss the original portal and build a new one.
		Optional<BlockPos> partner = info.pairIn(destId);
		if (partner.isPresent()) {
			BlockPos pairPos = partner.get();
			if (newLevel.getBlockState(pairPos).is(this)) {
				Direction.Axis dstAxis = newLevel.getBlockState(pairPos).getValue(AXIS);
				return transitionTo(newLevel, pairPos, srcAxis, dstAxis, entity, DimensionTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(pairPos)));
			}
			info.pairs.remove(destId); // partner was destroyed
			registry.setDirty();
			net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(currentLevel, info.pos);
		}
		WorldBorder border = newLevel.getWorldBorder();
		double scale = DimensionType.getTeleportationScale(currentLevel.dimensionType(), newLevel.dimensionType());
		BlockPos approx = border.clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);

		BlockPos bottom;
		Direction.Axis dstAxis;
		DimensionTransition.PostDimensionTransition post;
		Optional<BlockPos> existing = findClosestPortal(newLevel, approx, searchRadius(destKey), border);
		if (existing.isPresent()) {
			BlockPos found = existing.get();
			bottom = bottomOf(newLevel, found);
			dstAxis = newLevel.getBlockState(found).getValue(AXIS);
			post = DimensionTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(found));
		} else {
			Optional<BlockPos> created = createPortal(newLevel, approx, srcAxis);
			if (created.isEmpty())
				return null;
			bottom = created.get();
			dstAxis = srcAxis;
			post = DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET);
		}
		// remember the pairing both ways, per dimension (only fills in a dimension that doesn't have a partner yet)
		net.travelboy.thedeepforest.custom.PortalRegistry.Entry dest = registry.ensure(dimId(newLevel), bottom);
		boolean changed = info.pairs.putIfAbsent(dest.dim, dest.pos) == null;
		changed |= dest.pairs.putIfAbsent(info.dim, info.pos) == null;
		registry.setDirty();
		if (changed) { // a portal may have just gained split sides: update its "→ Overworld" / "→ Nether" labels
			net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(currentLevel, info.pos);
			net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(newLevel, bottom);
		}
		return transitionTo(newLevel, bottom, srcAxis, dstAxis, entity, post);
	}

	/** The direction the Portal Sign on this portal faces (the side you read it from), if it has one. */
	public static Optional<Direction> signFacing(BlockGetter level, BlockPos portalBottom) {
		BlockPos topFrame = portalBottom.above(2);
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockState s = level.getBlockState(topFrame.relative(dir));
			if (s.is(TheDeepForestModBlocks.PORTAL_SIGN.get()) && s.getValue(PortalSignBlock.FACING) == dir)
				return Optional.of(dir);
		}
		return Optional.empty();
	}

	/** Split sides are active on a Deep Forest portal with a sign and travel partners in both the Overworld and the Nether. */
	public static boolean isSplit(Level level, net.travelboy.thedeepforest.custom.PortalRegistry.Entry info) {
		return level.dimension() == DEEP_FOREST && info.pairs.containsKey(Level.OVERWORLD.location().toString()) && info.pairs.containsKey(Level.NETHER.location().toString())
				&& signFacing(level, info.pos).isPresent();
	}

	/**
	 * True if the entity went in from the sign side. Standing on the sign side you face into the portal, away from
	 * the sign, so the way you're facing tells which side you came from (more reliable than position, since you're
	 * standing inside the thin portal while it charges up).
	 */
	private static boolean enteredFromSignSide(Level level, BlockPos portalBottom, Entity entity) {
		Direction facing = signFacing(level, portalBottom).orElse(Direction.NORTH);
		Vec3 look = entity.getLookAngle();
		double toward = look.x * facing.getStepX() + look.z * facing.getStepZ();
		if (Math.abs(toward) > 1.0E-3)
			return toward < 0; // looking away from the sign = came in from the sign side
		// looking straight up/down: fall back to which side of the portal the entity is standing on
		double offset = (entity.getX() - (portalBottom.getX() + 0.5)) * facing.getStepX() + (entity.getZ() - (portalBottom.getZ() + 0.5)) * facing.getStepZ();
		return offset >= 0;
	}

	private static DimensionTransition transitionTo(ServerLevel newLevel, BlockPos bottom, Direction.Axis srcAxis, Direction.Axis dstAxis, Entity entity, DimensionTransition.PostDimensionTransition post) {
		Vec3 target = new Vec3(bottom.getX() + 0.5, bottom.getY(), bottom.getZ() + 0.5);
		Vec3 safe = PortalShape.findCollisionFreePosition(target, newLevel, entity, entity.getDimensions(entity.getPose()));
		// keep the entity's rotation and motion, turned 90 degrees when the two portals face different ways (like Nether portals)
		float rotation = srcAxis == dstAxis ? 0.0F : 90.0F;
		Vec3 motion = entity.getDeltaMovement();
		Vec3 speed = srcAxis == dstAxis ? motion : new Vec3(motion.z, motion.y, -motion.x);
		return new DimensionTransition(newLevel, safe, speed, entity.getYRot() + rotation, entity.getXRot(), post);
	}

	/** Forget a portal (name, toggle, link) once it's gone. */
	@Override
	public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!newState.is(this) && world instanceof ServerLevel level) {
			net.travelboy.thedeepforest.custom.PortalRegistry registry = net.travelboy.thedeepforest.custom.PortalRegistry.get(level.getServer());
			// partners of this portal lose it as a travel partner, which can end their split sides
			java.util.List<java.util.Map.Entry<String, BlockPos>> partners = new java.util.ArrayList<>();
			for (BlockPos p : new BlockPos[]{pos, pos.below()})
				registry.find(dimId(level), p).ifPresent(e -> e.pairs.forEach((d, bp) -> partners.add(java.util.Map.entry(d, bp))));
			registry.remove(dimId(level), pos);
			registry.remove(dimId(level), pos.below());
			for (java.util.Map.Entry<String, BlockPos> partner : partners) {
				ServerLevel other = level.getServer().getLevel(levelKey(partner.getKey()));
				if (other != null)
					net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(other, partner.getValue());
			}
			// the name is gone with the portal, so take down the floating label too
			net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(level, pos);
			net.travelboy.thedeepforest.custom.PortalSignLabels.refreshForPortal(level, pos.below());
		}
		super.onRemove(state, world, pos, newState, movedByPiston);
	}

	private Optional<BlockPos> findClosestPortal(ServerLevel level, BlockPos approx, int radius, WorldBorder border) {
		PoiManager poi = level.getPoiManager();
		poi.ensureLoadedAndValid(level, approx, radius);
		return poi.getInSquare(type -> type.is(POI_KEY), approx, radius, PoiManager.Occupancy.ANY).map(PoiRecord::getPos).filter(border::isWithinBounds).filter(p -> level.getBlockState(p).is(this))
				.min(Comparator.<BlockPos>comparingDouble(p -> p.distSqr(approx)).thenComparingInt(Vec3i::getY));
	}

	// ------------------------------------------------------------------ building a portal on the other side

	private static boolean replaceable(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		return s.canBeReplaced() && s.getFluidState().isEmpty();
	}

	/** bottom = lower interior block. Ground row (h = -1) must be solid, rows 0..2 must be free. */
	private static boolean canHost(ServerLevel level, BlockPos bottom, Direction along, Direction across, int acrossOffset) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int w = -1; w <= 1; w++) {
			for (int h = -1; h <= 2; h++) {
				m.setWithOffset(bottom, along.getStepX() * w + across.getStepX() * acrossOffset, h, along.getStepZ() * w + across.getStepZ() * acrossOffset);
				if (h < 0 ? !level.getBlockState(m).isSolid() : !replaceable(level, m))
					return false;
			}
		}
		return true;
	}

	/**
	 * First free block above the ground at x/z. Level#getHeight returns the bottom of the world for chunks that
	 * aren't loaded yet (which is always the case the first time you travel somewhere), so that buried portals in
	 * the dirt. Loading the chunk first gives the real surface.
	 */
	private static int surfaceY(ServerLevel level, int x, int z) {
		return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
	}

	/** Builds a frame + portal near origin and returns the bottom portal block position. */
	public static Optional<BlockPos> createPortal(ServerLevel level, BlockPos origin, Direction.Axis axis) {
		Direction along = Direction.get(Direction.AxisDirection.POSITIVE, axis);
		Direction across = along.getClockWise();
		WorldBorder border = level.getWorldBorder();
		int maxY = Math.min(level.getMaxBuildHeight() - 1, level.getMinBuildHeight() + level.getLogicalHeight() - 1) - 3;

		// Dimensions with a roof (the Nether): the "surface" would be the bedrock ceiling, so scan each column
		// for air pockets with solid ground instead. Open dimensions use the real surface.
		boolean ceiling = level.dimensionType().hasCeiling();
		BlockPos[] found = new BlockPos[2]; // [0] full fit (space on both sides), [1] partial fit
		double[] dist = {-1, -1};
		java.util.function.Consumer<BlockPos> consider = bottom -> {
			if (!canHost(level, bottom, along, across, 0))
				return;
			double d = origin.distSqr(bottom);
			int slot = canHost(level, bottom, along, across, -1) && canHost(level, bottom, along, across, 1) ? 0 : 1;
			if (dist[slot] < 0 || d < dist[slot]) {
				dist[slot] = d;
				found[slot] = bottom.immutable();
			}
		};
		for (BlockPos.MutableBlockPos column : BlockPos.spiralAround(origin, 16, Direction.EAST, Direction.SOUTH)) {
			if (!border.isWithinBounds(column))
				continue;
			if (ceiling) {
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(column.getX(), maxY, column.getZ());
				for (int y = maxY; y > level.getMinBuildHeight() + 1; y--) {
					p.setY(y);
					if (replaceable(level, p) && level.getBlockState(p.below()).isSolid())
						consider.accept(p);
				}
			} else {
				int surface = surfaceY(level, column.getX(), column.getZ());
				if (surface <= maxY && surface > level.getMinBuildHeight())
					consider.accept(new BlockPos(column.getX(), surface, column.getZ()));
			}
		}
		BlockPos chosen = found[0] != null ? found[0] : found[1];

		BlockState frame = net.travelboy.thedeepforest.init.TheDeepForestModTags.frameBlock().defaultBlockState();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		BlockPos best = chosen;
		if (best == null) {
			// nothing suitable nearby: make a small platform with clear space
			int y = ceiling ? net.minecraft.util.Mth.clamp(origin.getY(), Math.max(level.getMinBuildHeight() + 2, 70), maxY - 3) : surfaceY(level, origin.getX(), origin.getZ());
			y = Math.max(level.getMinBuildHeight() + 2, Math.min(y, maxY));
			best = border.clampToBounds(new BlockPos(origin.getX(), y, origin.getZ()));
			for (int a = -1; a <= 1; a++) {
				for (int w = -1; w <= 1; w++) {
					for (int h = -1; h <= 2; h++) {
						m.setWithOffset(best, along.getStepX() * w + across.getStepX() * a, h, along.getStepZ() * w + across.getStepZ() * a);
						level.setBlockAndUpdate(m, h < 0 ? frame : Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		// 6-block frame
		level.setBlock(best.below(), frame, 3);
		level.setBlock(best.above(2), frame, 3);
		for (int h = 0; h <= 1; h++) {
			level.setBlock(best.above(h).relative(along), frame, 3);
			level.setBlock(best.above(h).relative(along.getOpposite()), frame, 3);
		}
		BlockState portal = TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get().defaultBlockState().setValue(AXIS, axis);
		level.setBlock(best, portal, 18);
		level.setBlock(best.above(), portal, 18);
		net.travelboy.thedeepforest.custom.PortalRegistry.get(level.getServer()).ensure(dimId(level), best);
		return Optional.of(best.immutable());
	}

	// ------------------------------------------------------------------ looks

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(120) == 0)
			level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.4F, random.nextFloat() * 0.2F + 0.5F, false);
		boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
		for (int i = 0; i < 2; i++) {
			double flip = (random.nextInt(2) * 2 - 1) * 0.3;
			double x = pos.getX() + (alongX ? random.nextDouble() : 0.5 + flip);
			double z = pos.getZ() + (alongX ? 0.5 + flip : random.nextDouble());
			double y = pos.getY() + random.nextDouble();
			if (random.nextInt(3) == 0)
				level.addParticle(ParticleTypes.GLOW, x, y, z, 0.0, -0.04 - random.nextDouble() * 0.04, 0.0);
			else // small near-black ink droplets, same as the lighting animation (half the size of squid ink)
				level.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(5 / 255F, 8 / 255F, 6 / 255F), 2.2F), x, y, z, 0.0, -0.4 - random.nextDouble() * 0.4, 0.0);
		}
	}

	// ------------------------------------------------------------------ screen overlay while standing in the portal (client only)

	/**
	 * Vanilla's portal "confusion" effect (screen wobble, whoosh sound, fade timing) is kept, but its overlay is
	 * hard-coded to the Nether portal texture (Gui#extractPortalOverlay). While the effect comes from a Deep Forest
	 * portal, the vanilla overlay is hidden for that one layer and our own portal texture is drawn instead, using
	 * the same fade curve.
	 */
	@EventBusSubscriber(modid = "the_deep_forest", value = net.neoforged.api.distmarker.Dist.CLIENT)
	public static class ClientEffects {
		private static boolean fromDeepForestPortal = false;
		private static boolean suppressed = false;
		private static float savedIntensity, savedOldIntensity;

		/** Remember which kind of portal the player was last standing in (the effect keeps fading after leaving it). */
		@SubscribeEvent
		public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
			net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
			if (player == null)
				return;
			restore(player);
			net.minecraft.world.phys.AABB box = player.getBoundingBox().deflate(1.0E-3);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				BlockState state = player.level().getBlockState(pos);
				if (state.is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())) {
					fromDeepForestPortal = true;
					return;
				}
				if (state.is(Blocks.NETHER_PORTAL)) {
					fromDeepForestPortal = false;
					return;
				}
			}
		}

		@SubscribeEvent
		public static void onLayerPre(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
			net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
			if (player == null || !fromDeepForestPortal || !event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CAMERA_OVERLAYS))
				return;
			if (player.spinningEffectIntensity > 0.0F || player.oSpinningEffectIntensity > 0.0F) {
				savedIntensity = player.spinningEffectIntensity;
				savedOldIntensity = player.oSpinningEffectIntensity;
				player.spinningEffectIntensity = 0.0F;
				player.oSpinningEffectIntensity = 0.0F;
				suppressed = true;
			}
		}

		@SubscribeEvent
		public static void onLayerPost(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (!suppressed || mc.player == null || !event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CAMERA_OVERLAYS))
				return;
			restore(mc.player);
			// like vanilla: while nauseous the spin intensity is the nausea's, and no portal overlay is drawn
			if (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION))
				return;
			float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
			float alpha = net.minecraft.util.Mth.lerp(partial, mc.player.oSpinningEffectIntensity, mc.player.spinningEffectIntensity);
			if (alpha <= 0.0F)
				return;
			if (alpha < 1.0F) { // same curve as the vanilla overlay
				alpha *= alpha;
				alpha *= alpha;
				alpha = alpha * 0.8F + 0.2F;
			}
			net.minecraft.client.gui.GuiGraphics graphics = event.getGuiGraphics();
			net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get().defaultBlockState());
			com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
			com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
			com.mojang.blaze3d.systems.RenderSystem.enableBlend();
			graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
			graphics.blit(0, 0, -90, graphics.guiWidth(), graphics.guiHeight(), sprite);
			com.mojang.blaze3d.systems.RenderSystem.disableBlend();
			com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
			com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
			graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		}

		private static void restore(net.minecraft.client.player.LocalPlayer player) {
			if (suppressed) {
				player.spinningEffectIntensity = savedIntensity;
				player.oSpinningEffectIntensity = savedOldIntensity;
				suppressed = false;
			}
		}
	}

	// ------------------------------------------------------------------ registration: portal point of interest + creative tab extras

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.POINT_OF_INTEREST_TYPE, POI_ID, () -> new PoiType(ImmutableSet.copyOf(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get().getStateDefinition().getPossibleStates()), 0, 1));
		}

		/** Adds Deepwood Leaves to The Deep Forest tab right after the planks (the tab itself lists them without the leaves). */
		@SubscribeEvent
		public static void onBuildTab(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey().equals(TheDeepForestModTabs.THE_DEEP_FOREST_TAB.getKey()))
				event.insertAfter(new ItemStack(TheDeepForestModBlocks.DEEPWOOD_PLANKS.get()), new ItemStack(TheDeepForestModBlocks.DEEPWOOD_LEAVES.get()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		}
	}
}
