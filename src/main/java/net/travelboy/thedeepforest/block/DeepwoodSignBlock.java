package net.travelboy.thedeepforest.block;

import net.travelboy.thedeepforest.init.TheDeepForestModWoodTypes;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/** Standing Deepwood Sign: a vanilla sign in the deepwood wood type (texture entity/signs/deepwood_sign). */
public class DeepwoodSignBlock extends StandingSignBlock {
	public DeepwoodSignBlock(BlockBehaviour.Properties properties) {
		super(TheDeepForestModWoodTypes.DEEPWOOD_SIGN_WOOD_TYPE, properties.mapColor(MapColor.COLOR_BLACK).sound(SoundType.WOOD).strength(1f).ignitedByLava().instrument(NoteBlockInstrument.BASS).forceSolidOn());
	}

	@Override
	public int getLightBlock(BlockState state, BlockGetter worldIn, BlockPos pos) {
		return 0;
	}

	@Override
	public int getFlammability(BlockState state, BlockGetter world, BlockPos pos, Direction face) {
		return 5;
	}

	@Override
	public int getFireSpreadSpeed(BlockState state, BlockGetter world, BlockPos pos, Direction face) {
		return 5;
	}
}