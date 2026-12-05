package net.travelboy.thedeepforest.custom;

import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;

import java.util.ArrayList;

/**
 * The Deep Forest is peaceful: no mob ever spawns there naturally, even though it is always night.
 * The biome already has no spawners, but other mods and modpacks can add spawns to every biome with
 * biome modifiers, so natural spawning is also cleared here for this dimension only.
 * Config option blockMobSpawns turns this off, so modpacks can add mobs to the Deep Forest.
 */
@Mod.EventBusSubscriber(modid = "the_deep_forest")
public class NoMobSpawns {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("the_deep_forest", "the_deep_forest_dimension"));

	@SubscribeEvent
	public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
		if (!net.travelboy.thedeepforest.DeepForestConfig.BLOCK_MOB_SPAWNS.get() || !(event.getLevel() instanceof Level level) || !level.dimension().equals(DIMENSION))
			return;
		for (MobSpawnSettings.SpawnerData data : new ArrayList<>(event.getSpawnerDataList()))
			event.removeSpawnerData(data);
	}
}
