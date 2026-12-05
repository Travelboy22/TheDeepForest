package net.travelboy.thedeepforest.compat.kubejs;

import net.travelboy.thedeepforest.api.DeepForestEvents;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

/** DeepForestEvents.portalLit: event.level, event.pos (lower portal block), event.axis ("x" or "z"), event.entity (who placed the block, may be null). */
public class PortalLitKubeEvent implements KubeLevelEvent {
	private final DeepForestEvents.PortalLit event;

	public PortalLitKubeEvent(DeepForestEvents.PortalLit event) {
		this.event = event;
	}

	@Override
	public Level getLevel() {
		return event.getLevel();
	}

	public BlockPos getPos() {
		return event.getPos();
	}

	public String getAxis() {
		return event.getAxis().getName();
	}

	@Nullable
	public Entity getEntity() {
		return event.getEntity();
	}
}
