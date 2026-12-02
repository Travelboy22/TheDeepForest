package net.travelboy.thedeepforest.block;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;
import net.travelboy.thedeepforest.custom.PortalSignNetwork;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.EnumMap;

/**
 * Portal Sign: hangs on the front or back face of the TOP frame block of a Deep Forest portal (the side you
 * walk into), one per portal. Right-click opens the rename / toggle / link screen for that portal.
 */
public class PortalSignBlock extends Block {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(Direction.NORTH, Block.box(1, 4, 14, 15, 12, 16), Direction.SOUTH, Block.box(1, 4, 0, 15, 12, 2),
			Direction.EAST, Block.box(0, 4, 1, 2, 12, 15), Direction.WEST, Block.box(14, 4, 1, 16, 12, 15)));

	public PortalSignBlock(BlockBehaviour.Properties properties) {
		super(properties.sound(SoundType.WOOD).strength(1.0F).noCollission().pushReaction(PushReaction.DESTROY).isRedstoneConductor((bs, br, bp) -> false));
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	// ------------------------------------------------------------------ placement rules

	/** The block the sign hangs on. */
	public static BlockPos supportOf(BlockState state, BlockPos pos) {
		return pos.relative(state.getValue(FACING).getOpposite());
	}

	/**
	 * Valid spot: the support is the top frame block of a lit portal (portal directly below it), and the sign is on
	 * the face you walk into (front/back of the portal), not the top or the left/right sides.
	 */
	public static boolean isPortalFace(BlockGetter level, BlockPos support, Direction face) {
		if (!face.getAxis().isHorizontal() || !DeepForestPortalBlock.isFrame(level, support))
			return false;
		BlockState below = level.getBlockState(support.below());
		return below.is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get()) && below.getValue(DeepForestPortalBlock.AXIS) != face.getAxis();
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		BlockPos support = context.getClickedPos().relative(face.getOpposite());
		if (!isPortalFace(context.getLevel(), support, face))
			return null; // can only go on the front/back of a portal's top frame block
		return this.defaultBlockState().setValue(FACING, face);
	}

	/** Only one sign per portal: a second one pops off. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level.isClientSide())
			return;
		Direction facing = state.getValue(FACING);
		BlockPos otherSide = supportOf(state, pos).relative(facing.getOpposite());
		BlockState other = level.getBlockState(otherSide);
		if (other.is(this) && other.getValue(FACING) == facing.getOpposite()) {
			level.destroyBlock(pos, true);
			if (placer instanceof Player player)
				player.displayClientMessage(Component.literal("This portal already has a sign."), true);
		} else if (level instanceof ServerLevel serverLevel) {
			net.travelboy.thedeepforest.custom.PortalSignLabels.update(serverLevel, pos); // show the portal's name if it has one
		}
	}

	/** Take the floating name away with the sign. */
	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!newState.is(this) && level instanceof ServerLevel serverLevel)
			net.travelboy.thedeepforest.custom.PortalSignLabels.removeForSign(serverLevel, pos, state.getValue(FACING));
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return DeepForestPortalBlock.isFrame(level, supportOf(state, pos));
	}

	@Override
	public BlockState updateShape(BlockState state, Direction directionToNeighbour, BlockState neighbourState, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
		return directionToNeighbour.getOpposite() == state.getValue(FACING) && !state.canSurvive(level, pos)
				? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, directionToNeighbour, neighbourState, level, pos, neighbourPos);
	}

	// ------------------------------------------------------------------ using it

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			BlockPos portalTop = supportOf(state, pos).below();
			if (!serverLevel.getBlockState(portalTop).is(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())) {
				serverPlayer.displayClientMessage(Component.literal("Light the portal first."), true);
			} else {
				BlockPos bottom = DeepForestPortalBlock.bottomOf(serverLevel, portalTop);
				net.travelboy.thedeepforest.custom.PortalSignLabels.refreshIfStale(serverLevel, bottom); // fixes labels that drifted out of sync
				PortalSignNetwork.sendOpen(serverPlayer, serverLevel, bottom);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
