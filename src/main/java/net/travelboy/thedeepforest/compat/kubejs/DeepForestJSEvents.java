package net.travelboy.thedeepforest.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** The script events, used in server scripts as DeepForestEvents.portalLit(event => { ... }) and so on. All can be cancelled with event.cancel(). */
public interface DeepForestJSEvents {
	EventGroup GROUP = EventGroup.of("DeepForestEvents");

	/** Igniter blocks filled a frame and are about to corrupt into a portal. */
	EventHandler PORTAL_LIT = GROUP.server("portalLit", () -> PortalLitKubeEvent.class).hasResult();
	/** An entity is about to travel through a portal; event.setDestination(dimension, x, y, z) sends it elsewhere. */
	EventHandler PORTAL_TRAVEL = GROUP.server("portalTravel", () -> PortalTravelKubeEvent.class).hasResult();
	/** An escape camp is about to generate; event.setStyle(name) and event.setLootTable(id) change it. Runs during world generation. */
	EventHandler CAMP_GENERATE = GROUP.server("campGenerate", () -> CampGenerateKubeEvent.class).hasResult();
}
