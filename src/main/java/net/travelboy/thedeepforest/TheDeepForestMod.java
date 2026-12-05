package net.travelboy.thedeepforest;

import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import net.travelboy.thedeepforest.init.TheDeepForestModTabs;
import net.travelboy.thedeepforest.init.TheDeepForestModTreeDecorators;
import net.travelboy.thedeepforest.init.TheDeepForestModItems;
import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;
import net.travelboy.thedeepforest.custom.PortalSignNetwork;

import net.minecraftforge.fml.util.thread.SidedThreadGroups;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.MinecraftForge;

import net.minecraft.server.TickTask;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Queue;
import java.util.PriorityQueue;
import java.util.Comparator;

import it.unimi.dsi.fastutil.ints.IntObjectPair;
import it.unimi.dsi.fastutil.ints.IntObjectImmutablePair;

/**
 * Mod entry point for The Deep Forest (Forge 1.20.1).
 *
 * Registers blocks, items, the guide book recipe, the creative tab, the tree decorators, the Portal Sign network
 * channel and the config. Everything else hooks itself up with @Mod.EventBusSubscriber classes: portal travel
 * (block/DeepForestPortalBlock), lighting (block/CorruptingObsidianBlock), Portal Signs (custom/PortalSign*),
 * worldgen (custom/EscapeCacheFeature, ConfigRarityFilter) and the no-spawn rule (custom/NoMobSpawns). The optional
 * KubeJS plugin in compat/kubejs is loaded by KubeJS itself (kubejs.plugins.txt) and is never touched from here,
 * so the mod runs without KubeJS.
 */
@Mod("the_deep_forest")
public class TheDeepForestMod {
	public static final Logger LOGGER = LogManager.getLogger(TheDeepForestMod.class);
	public static final String MODID = "the_deep_forest";

	public TheDeepForestMod() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DeepForestConfig.SPEC);
		IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
		MinecraftForge.EVENT_BUS.register(this);
		TheDeepForestModBlocks.REGISTRY.register(modEventBus);
		TheDeepForestModItems.REGISTRY.register(modEventBus);
		net.travelboy.thedeepforest.guide.GuideBookRecipe.register(modEventBus);
		TheDeepForestModTabs.REGISTRY.register(modEventBus);
		TheDeepForestModTreeDecorators.REGISTRY.register(modEventBus);
		PortalSignNetwork.register();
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
	public void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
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
