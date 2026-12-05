package net.travelboy.thedeepforest;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import net.travelboy.thedeepforest.init.TheDeepForestModTabs;
import net.travelboy.thedeepforest.init.TheDeepForestModItems;
import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.util.thread.SidedThreadGroups;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.IEventBus;

import net.minecraft.server.TickTask;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Queue;
import java.util.PriorityQueue;
import java.util.Comparator;

import it.unimi.dsi.fastutil.ints.IntObjectPair;
import it.unimi.dsi.fastutil.ints.IntObjectImmutablePair;

/**
 * Mod entry point for The Deep Forest (NeoForge 1.21.1).
 *
 * Registers blocks, items, the guide book recipe, the creative tab and the config. Everything else hooks itself
 * up with @EventBusSubscriber classes: portal travel (block/DeepForestPortalBlock), lighting (block/CorruptingObsidianBlock),
 * Portal Signs (custom/PortalSign*), worldgen (custom/EscapeCacheFeature, the tree decorators, ConfigRarityFilter)
 * and the no-spawn rule (custom/NoMobSpawns). The optional KubeJS plugin in compat/kubejs is loaded by KubeJS
 * itself (kubejs.plugins.txt) and is never touched from here, so the mod runs without KubeJS.
 */
@Mod("the_deep_forest")
public class TheDeepForestMod {
	public static final Logger LOGGER = LogManager.getLogger(TheDeepForestMod.class);
	public static final String MODID = "the_deep_forest";

	public TheDeepForestMod(IEventBus modEventBus, ModContainer container) {
		container.registerConfig(ModConfig.Type.COMMON, DeepForestConfig.SPEC);
		NeoForge.EVENT_BUS.register(this);
		TheDeepForestModBlocks.REGISTRY.register(modEventBus);
		TheDeepForestModItems.REGISTRY.register(modEventBus);
		net.travelboy.thedeepforest.guide.GuideBookRecipe.register(modEventBus);
		TheDeepForestModTabs.REGISTRY.register(modEventBus);
	}

	// A small "run this N ticks later on the server thread" queue. Used to light a portal one tick after the
	// igniter block was placed, once the placement has fully finished.
	private static final Queue<IntObjectPair<Runnable>> workToBeScheduled = new ConcurrentLinkedQueue<>();
	private static final PriorityQueue<TickTask> workQueue = new PriorityQueue<>(Comparator.comparingInt(TickTask::getTick));

	public static void queueServerWork(int delay, Runnable action) {
		if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER)
			workToBeScheduled.add(new IntObjectImmutablePair<>(delay, action));
	}

	@SubscribeEvent
	public void tick(ServerTickEvent.Post event) {
		int currentTick = event.getServer().getTickCount();
		IntObjectPair<Runnable> work;
		while ((work = workToBeScheduled.poll()) != null) {
			workQueue.add(new TickTask(currentTick + work.leftInt(), work.right()));
		}
		while (!workQueue.isEmpty() && currentTick >= workQueue.peek().getTick()) {
			workQueue.poll().run();
		}
	}
}
