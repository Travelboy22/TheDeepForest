package net.travelboy.thedeepforest.custom;

import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.Set;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayDeque;

import com.mojang.serialization.MapCodec;

/**
 * Tree decorator "the_deep_forest:trim_loose_leaves".
 * Leaves survive only if they connect back to a log within 6 steps (through other leaves). The scattered
 * canopy styles sometimes drop leaves outside that range, which then decay a few seconds after you see them.
 * This runs the same 6-step check while the tree is generating and removes any leaf that wouldn't make it,
 * so every leaf that remains is permanent.
 */
public class TrimLooseLeavesDecorator extends TreeDecorator {
	public static final TrimLooseLeavesDecorator INSTANCE = new TrimLooseLeavesDecorator();
	public static final MapCodec<TrimLooseLeavesDecorator> CODEC = MapCodec.unit(() -> INSTANCE);
	public static final TreeDecoratorType<TrimLooseLeavesDecorator> TYPE = new TreeDecoratorType<>(CODEC);
	private static final int MAX_DISTANCE = 6; // same limit leaves use to decide whether to decay

	@Override
	protected TreeDecoratorType<?> type() {
		return TYPE;
	}

	@Override
	public void place(TreeDecorator.Context context) {
		Set<BlockPos> leaves = new HashSet<>(context.leaves());
		if (leaves.isEmpty())
			return;
		Map<BlockPos, Integer> distance = new HashMap<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (BlockPos log : context.logs()) {
			// before 1.21.2 the dirt placed under the trunk is in the log list too: only real logs keep leaves alive
			if (!context.level().isStateAtPosition(log, s -> s.is(net.minecraft.tags.BlockTags.LOGS)))
				continue;
			distance.put(log, 0);
			queue.add(log);
		}
		while (!queue.isEmpty()) {
			BlockPos pos = queue.poll();
			int d = distance.get(pos);
			if (d >= MAX_DISTANCE)
				continue;
			for (Direction dir : Direction.values()) {
				BlockPos next = pos.relative(dir);
				if (leaves.contains(next) && !distance.containsKey(next)) {
					distance.put(next, d + 1);
					queue.add(next);
				}
			}
		}
		for (BlockPos leaf : leaves) {
			if (!distance.containsKey(leaf))
				context.setBlock(leaf, Blocks.AIR.defaultBlockState());
		}
	}

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.TREE_DECORATOR_TYPE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "trim_loose_leaves"), () -> TYPE);
		}
	}
}
