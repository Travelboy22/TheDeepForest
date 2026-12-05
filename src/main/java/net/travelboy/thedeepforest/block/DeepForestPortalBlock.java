package net.travelboy.thedeepforest.block;

import net.travelboy.thedeepforest.init.TheDeepForestModTabs;
import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelAccessor;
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
 * 1.20.1 has no generic portal API, so {@link #entityInside} counts the charge-up itself and then calls
 * {@link #getPortalDestination}, which picks the destination in this order: Portal Sign link, remembered travel
 * partner, closest existing portal near the scaled position, or a newly built portal. Portal names, links and
 * partners live in {@link net.travelboy.thedeepforest.custom.PortalRegistry}. The destination is then offered to
 * integrations (DeepForestEvents.portalTravel / the KubeJS portalTravel event), which may change or cancel it, and
 * the entity is moved with Forge's ITeleporter ({@link Destination#teleport}).
 */
public class DeepForestPortalBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(Direction.Axis.X, Block.box(0, 0, 6, 16, 16, 10), Direction.Axis.Z, Block.box(6, 0, 0, 10, 16, 16));

	public static final ResourceKey<Level> DEEP_FOREST = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("the_deep_forest", "the_deep_forest_dimension"));
	public static final ResourceLocation POI_ID = new ResourceLocation("the_deep_forest", "deep_forest_portal");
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
	public ItemStack getCloneItemStack(BlockGetter world, BlockPos pos, BlockState state) {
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

	/**
	 * 1.20.1 has no generic portal API (only the hard-coded Nether portal), so the charge-up is tracked here:
	 * players wait config chargeTicks, or the same time as for a Nether portal (80 ticks, 1 in creative) when it is -1;
	 * other entities go through at once.
	 * On the client the vanilla "inside portal" flag only drives the confusion effect (screen wobble + overlay).
	 */
	private static final Map<Entity, long[]> INSIDE = new java.util.WeakHashMap<>(); // entity -> {last game tick, ticks inside}

	@Override
	public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
		if (entity.isPassenger() || entity.isVehicle() || !entity.canChangeDimensions())
			return;
		if (level.isClientSide()) {
			if (entity instanceof Player)
				entity.handleInsidePortal(pos);
			return;
		}
		if (!(level instanceof ServerLevel serverLevel))
			return;
		if (entity.isOnPortalCooldown()) {
			entity.setPortalCooldown(cooldownTicks(entity)); // just arrived: stay put until the player steps out
			INSIDE.remove(entity);
			return;
		}
		long now = level.getGameTime();
		long[] t = INSIDE.computeIfAbsent(entity, e -> new long[]{now - 1, 0});
		if (t[0] == now)
			return; // already counted this tick (standing in both portal blocks)
		// like the original (vanilla 1.21 portals): time outside the portal drains the charge by 4 per tick instead of resetting it
		t[1] = Math.max(0, t[1] - 4 * (now - t[0] - 1)) + 1;
		t[0] = now;
		if (t[1] >= chargeTicks(entity)) {
			INSIDE.remove(entity);
			entity.setPortalCooldown(cooldownTicks(entity));
			Destination dest = getPortalDestination(serverLevel, entity, pos);
			if (dest != null)
				dest.teleport(entity);
		}
	}

	/** Charge-up time: config chargeTicks for players (-1 = vanilla Nether portal wait), at once for other entities. */
	private static int chargeTicks(Entity entity) {
		int configured = net.travelboy.thedeepforest.DeepForestConfig.PORTAL_CHARGE_TICKS.get();
		return configured >= 0 && entity instanceof Player ? configured : entity.getPortalWaitTime();
	}

	/** Cooldown after travelling: config cooldownTicks, or vanilla's (10 ticks for players, 300 for others) when it is -1. */
	private static int cooldownTicks(Entity entity) {
		int configured = net.travelboy.thedeepforest.DeepForestConfig.PORTAL_COOLDOWN_TICKS.get();
		return configured >= 0 ? configured : entity.getDimensionChangingDelay();
	}

	/** Where an entity going through a portal ends up (replaces 1.21's DimensionTransition). */
	public record Destination(ServerLevel newLevel, Vec3 pos, Vec3 speed, float yRot, float xRot, BlockPos ticketPos) {
		public void teleport(Entity entity) {
			if (ticketPos != null)
				newLevel.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(ticketPos), 3, ticketPos);
			entity.changeDimension(newLevel, new ITeleporter() {
				@Override
				public PortalInfo getPortalInfo(Entity e, ServerLevel destWorld, java.util.function.Function<ServerLevel, PortalInfo> defaultPortalInfo) {
					return new PortalInfo(pos, speed, yRot, xRot);
				}

				@Override
				public boolean isVanilla() {
					return false;
				}
			});
		}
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
		return ResourceKey.create(Registries.DIMENSION, new ResourceLocation(id));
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

	/** Works out the destination and lets integrations change or cancel it (null cancels the trip). */
	public Destination getPortalDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
		Destination dest = findDestination(currentLevel, entity, portalEntryPos);
		if (dest == null)
			return null;
		BlockPos from = bottomOf(currentLevel, portalEntryPos);
		BlockPos arrivalPortal = BlockPos.containing(dest.pos());
		BlockPos toPortal = dest.newLevel().getBlockState(arrivalPortal).is(this) ? bottomOf(dest.newLevel(), arrivalPortal) : null;
		net.travelboy.thedeepforest.api.DeepForestEvents.PortalTravel event = net.travelboy.thedeepforest.api.DeepForestEvents.firePortalTravel(entity, currentLevel, from, dest.newLevel(), dest.pos(), toPortal);
		if (event != null) {
			if (event.isCancelled())
				return null;
			if (event.isChanged())
				dest = new Destination(event.getToLevel(), event.getToPos(), dest.speed(), dest.yRot(), dest.xRot(), BlockPos.containing(event.getToPos()));
		}
		return dest;
	}

	/** The mod's own destination logic (link, partner, nearest portal, new portal), before integrations get a say. */
	private Destination findDestination(ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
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
				return transitionTo(linkLevel, linkPos, srcAxis, dstAxis, entity, linkPos);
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
				return transitionTo(newLevel, pairPos, srcAxis, dstAxis, entity, pairPos);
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
		BlockPos ticket;
		Optional<BlockPos> existing = findClosestPortal(newLevel, approx, searchRadius(destKey), border);
		if (existing.isPresent()) {
			BlockPos found = existing.get();
			bottom = bottomOf(newLevel, found);
			dstAxis = newLevel.getBlockState(found).getValue(AXIS);
			ticket = found;
		} else {
			Optional<BlockPos> created = createPortal(newLevel, approx, srcAxis);
			if (created.isEmpty())
				return null;
			bottom = created.get();
			dstAxis = srcAxis;
			ticket = bottom;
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
		return transitionTo(newLevel, bottom, srcAxis, dstAxis, entity, ticket);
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

	private static Destination transitionTo(ServerLevel newLevel, BlockPos bottom, Direction.Axis srcAxis, Direction.Axis dstAxis, Entity entity, BlockPos ticket) {
		Vec3 target = new Vec3(bottom.getX() + 0.5, bottom.getY(), bottom.getZ() + 0.5);
		Vec3 safe = findCollisionFreePosition(target, newLevel, entity, entity.getDimensions(entity.getPose()));
		// keep the entity's rotation and motion, turned 90 degrees when the two portals face different ways (like Nether portals)
		float rotation = srcAxis == dstAxis ? 0.0F : 90.0F;
		Vec3 motion = entity.getDeltaMovement();
		Vec3 speed = srcAxis == dstAxis ? motion : new Vec3(motion.z, motion.y, -motion.x);
		return new Destination(newLevel, safe, speed, entity.getYRot() + rotation, entity.getXRot(), ticket);
	}

	/** Copy of PortalShape#findCollisionFreePosition (private in 1.20.1). */
	private static Vec3 findCollisionFreePosition(Vec3 pos, ServerLevel level, Entity entity, EntityDimensions dims) {
		if (dims.width > 4.0F || dims.height > 4.0F)
			return pos;
		double halfHeight = dims.height / 2.0D;
		Vec3 center = pos.add(0.0D, halfHeight, 0.0D);
		net.minecraft.world.phys.shapes.VoxelShape shape = Shapes.create(AABB.ofSize(center, dims.width, 0.0D, dims.width).expandTowards(0.0D, 1.0D, 0.0D).inflate(1.0E-6D));
		return level.findFreePosition(entity, shape, center, dims.width, dims.height, dims.width).map(p -> p.subtract(0.0D, halfHeight, 0.0D)).orElse(pos);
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
			best = border.clampToBounds(origin.getX(), y, origin.getZ());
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
	 * hard-coded to the Nether portal texture. While the effect comes from a Deep Forest portal, the vanilla portal
	 * overlay is cancelled and our own portal texture is drawn instead, using the same fade curve.
	 */
	@Mod.EventBusSubscriber(modid = "the_deep_forest", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
	public static class ClientEffects {
		private static boolean fromDeepForestPortal = false;

		/** Remember which kind of portal the player was last standing in (the effect keeps fading after leaving it). */
		@SubscribeEvent
		public static void onClientTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
			if (event.phase != net.minecraftforge.event.TickEvent.Phase.END)
				return;
			net.minecraft.client.player.LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
			if (player == null)
				return;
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
		public static void onOverlayPre(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) {
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
			if (mc.player == null || !fromDeepForestPortal || event.getOverlay() != net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PORTAL.type())
				return;
			event.setCanceled(true);
			if (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION))
				return;
			float alpha = net.minecraft.util.Mth.lerp(event.getPartialTick(), mc.player.oSpinningEffectIntensity, mc.player.spinningEffectIntensity);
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
			com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
			com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
			graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	// ------------------------------------------------------------------ registration: portal point of interest + creative tab extras

	@Mod.EventBusSubscriber(modid = "the_deep_forest", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.POINT_OF_INTEREST_TYPE, POI_ID, () -> new PoiType(ImmutableSet.copyOf(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get().getStateDefinition().getPossibleStates()), 0, 1));
		}

		/** Adds Deepwood Leaves to The Deep Forest tab right after the planks (the tab itself lists them without the leaves). */
		@SubscribeEvent
		public static void onBuildTab(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey().equals(TheDeepForestModTabs.THE_DEEP_FOREST_TAB.getKey()))
				event.getEntries().putAfter(new ItemStack(TheDeepForestModBlocks.DEEPWOOD_PLANKS.get()), new ItemStack(TheDeepForestModBlocks.DEEPWOOD_LEAVES.get()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
		}
	}
}
