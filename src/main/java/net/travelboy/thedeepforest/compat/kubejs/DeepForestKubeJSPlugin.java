package net.travelboy.thedeepforest.compat.kubejs;

import net.travelboy.thedeepforest.api.DeepForestEvents;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;

/**
 * Optional KubeJS integration (KubeJS 2101.x for NeoForge 1.21.1).
 *
 * KubeJS finds this class through src/main/resources/kubejs.plugins.txt and only when KubeJS is installed. Nothing
 * else in the mod refers to this package, so without KubeJS these classes are never loaded. The plugin registers a
 * {@link DeepForestEvents.Listener} that posts the mod's hooks as server script events in the group
 * {@code DeepForestEvents}: portalLit, portalTravel and campGenerate (see {@link DeepForestJSEvents}).
 */
public class DeepForestKubeJSPlugin implements KubeJSPlugin {
	private static boolean listenerRegistered;

	@Override
	public void init() {
		if (!listenerRegistered) { // init can run more than once; the Java listener must only be added once
			listenerRegistered = true;
			DeepForestEvents.register(new KubeJSListener());
		}
	}

	@Override
	public void registerEvents(EventGroupRegistry registry) {
		registry.register(DeepForestJSEvents.GROUP);
	}
}
