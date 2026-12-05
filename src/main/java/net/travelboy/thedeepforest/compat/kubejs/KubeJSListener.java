package net.travelboy.thedeepforest.compat.kubejs;

import net.travelboy.thedeepforest.api.DeepForestEvents;

import dev.latvian.mods.kubejs.script.ScriptType;

/** Bridges the mod's Java hooks to the KubeJS events; an event.cancel() in a script cancels the hook. */
final class KubeJSListener implements DeepForestEvents.Listener {
	@Override
	public void portalLit(DeepForestEvents.PortalLit event) {
		if (DeepForestJSEvents.PORTAL_LIT.hasListeners() && DeepForestJSEvents.PORTAL_LIT.post(ScriptType.SERVER, new PortalLitKubeEvent(event)).interruptFalse())
			event.setCancelled(true);
	}

	@Override
	public void portalTravel(DeepForestEvents.PortalTravel event) {
		if (DeepForestJSEvents.PORTAL_TRAVEL.hasListeners() && DeepForestJSEvents.PORTAL_TRAVEL.post(ScriptType.SERVER, new PortalTravelKubeEvent(event)).interruptFalse())
			event.setCancelled(true);
	}

	@Override
	public void campGenerate(DeepForestEvents.CampGenerate event) {
		if (DeepForestJSEvents.CAMP_GENERATE.hasListeners() && DeepForestJSEvents.CAMP_GENERATE.post(ScriptType.SERVER, new CampGenerateKubeEvent(event)).interruptFalse())
			event.setCancelled(true);
	}
}
