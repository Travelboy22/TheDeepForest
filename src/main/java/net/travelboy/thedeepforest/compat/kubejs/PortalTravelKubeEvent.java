package net.travelboy.thedeepforest.compat.kubejs;

import net.travelboy.thedeepforest.api.DeepForestEvents;

import dev.latvian.mods.kubejs.level.KubeLevelEvent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * DeepForestEvents.portalTravel: event.entity, event.level and event.fromDimension (where it comes from), event.fromPortal,
 * event.toDimension, event.toX/toY/toZ, event.toPortal (null after a change).
 * event.setDestination('minecraft:the_end', 0, 64, 0) sends the entity somewhere else; event.cancel() keeps it here.
 */
public class PortalTravelKubeEvent implements KubeLevelEvent {
	private final DeepForestEvents.PortalTravel event;

	public PortalTravelKubeEvent(DeepForestEvents.PortalTravel event) {
		this.event = event;
	}

	@Override
	public Level getLevel() {
		return event.getFromLevel();
	}

	public Entity getEntity() {
		return event.getEntity();
	}

	/** The dimension the entity comes from, like "minecraft:overworld". */
	public String getFromDimension() {
		return event.getFromLevel().dimension().location().toString();
	}

	public BlockPos getFromPortal() {
		return event.getFromPortal();
	}

	public String getToDimension() {
		return event.getToLevel().dimension().location().toString();
	}

	public double getToX() {
		return event.getToPos().x;
	}

	public double getToY() {
		return event.getToPos().y;
	}

	public double getToZ() {
		return event.getToPos().z;
	}

	@Nullable
	public BlockPos getToPortal() {
		return event.getToPortal();
	}

	/** Returns false (and changes nothing) if the dimension doesn't exist or isn't loaded. */
	public boolean setDestination(String dimension, double x, double y, double z) {
		ResourceLocation id = ResourceLocation.tryParse(dimension);
		return id != null && event.setDestination(ResourceKey.create(Registries.DIMENSION, id), new Vec3(x, y, z));
	}
}
