package net.travelboy.thedeepforest.init;

import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** The deepwood wood type used by the Deepwood signs (its name picks the sign texture). */
public class TheDeepForestModWoodTypes {
	public static final WoodType DEEPWOOD_SIGN_WOOD_TYPE = WoodType.register(new WoodType("the_deep_forest:deepwood_sign", BlockSetType.OAK));
}