package net.travelboy.thedeepforest.compat.kubejs;

import net.travelboy.thedeepforest.api.DeepForestEvents;

import dev.latvian.mods.kubejs.event.KubeEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * DeepForestEvents.campGenerate: event.pos, event.style, event.enabledStyles, event.lootTable.
 * event.setStyle('tent'), event.setLootTable('minecraft:chests/simple_dungeon'), event.cancel().
 * Runs during world generation, possibly off the main thread: keep the script to reading and setting these values.
 */
public class CampGenerateKubeEvent implements KubeEvent {
	private final DeepForestEvents.CampGenerate event;

	public CampGenerateKubeEvent(DeepForestEvents.CampGenerate event) {
		this.event = event;
	}

	public BlockPos getPos() {
		return event.getPos();
	}

	public String getStyle() {
		return event.getStyle();
	}

	public void setStyle(String style) {
		event.setStyle(style);
	}

	/** The styles enabled in the camp feature JSON. */
	public List<String> getEnabledStyles() {
		return event.getEnabledStyles();
	}

	/** All ten style names. */
	public List<String> getAllStyles() {
		return DeepForestEvents.CampStyles.ALL;
	}

	public String getLootTable() {
		return event.getLootTable().location().toString();
	}

	public void setLootTable(String id) {
		ResourceLocation rl = ResourceLocation.tryParse(id);
		if (rl != null)
			event.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, rl));
	}
}
