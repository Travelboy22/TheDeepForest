package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.DeepForestConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

/**
 * Placement modifier "the_deep_forest:config_rarity": like vanilla's rarity_filter (1 in N chunks), but N comes
 * from the mod's config, so pack makers can tune it without a datapack. Used by the placed features
 * deepwood_bush_patch ("setting": "bushes", config bushRarity) and black_tulip ("setting": "black_tulips",
 * config blackTulipRarity). A rarity of 0 turns the feature off. A datapack can still replace the placed feature
 * JSON with a plain rarity_filter instead.
 */
public class ConfigRarityFilter extends PlacementFilter {
	public static final MapCodec<ConfigRarityFilter> CODEC = Codec.STRING.fieldOf("setting").xmap(ConfigRarityFilter::new, f -> f.setting);
	public static final PlacementModifierType<ConfigRarityFilter> TYPE = () -> CODEC;

	private final String setting;

	public ConfigRarityFilter(String setting) {
		this.setting = setting;
	}

	private int chance() {
		return switch (setting) {
			case "bushes" -> DeepForestConfig.BUSH_RARITY.get();
			case "black_tulips" -> DeepForestConfig.BLACK_TULIP_RARITY.get();
			default -> 1; // unknown setting: always place
		};
	}

	@Override
	protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
		int chance = chance();
		return chance > 0 && random.nextFloat() < 1.0F / chance;
	}

	@Override
	public PlacementModifierType<?> type() {
		return TYPE;
	}
}
