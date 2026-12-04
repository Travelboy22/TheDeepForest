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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.IEventBus;

import net.minecraft.server.TickTask;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Queue;
import java.util.PriorityQueue;
import java.util.Comparator;

import it.unimi.dsi.fastutil.ints.IntObjectPair;
import it.unimi.dsi.fastutil.ints.IntObjectImmutablePair;

@Mod("the_deep_forest")
public class TheDeepForestMod {
	public static final Logger LOGGER = LogManager.getLogger(TheDeepForestMod.class);
	public static final String MODID = "the_deep_forest";

	public TheDeepForestMod(IEventBus modEventBus) {
		NeoForge.EVENT_BUS.register(this);
		TheDeepForestModBlocks.REGISTRY.register(modEventBus);
		TheDeepForestModItems.REGISTRY.register(modEventBus);
		net.travelboy.thedeepforest.guide.GuideBookRecipe.register(modEventBus);
		TheDeepForestModTabs.REGISTRY.register(modEventBus);
	}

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
