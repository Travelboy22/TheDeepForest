package net.travelboy.thedeepforest.custom;

import net.travelboy.thedeepforest.init.TheDeepForestModBlocks;

import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;

import com.mojang.serialization.MapCodec;

/**
 * Tree decorator "the_deep_forest:deep_roots": continues the trunk 2 logs straight down into the ground
 * (replacing dirt/grass under the trunk), so deepwood trees look rooted rather than sitting on top.
 */
public class DeepRootsDecorator extends TreeDecorator {
	public static final DeepRootsDecorator INSTANCE = new DeepRootsDecorator();
	public static final MapCodec<DeepRootsDecorator> CODEC = MapCodec.unit(() -> INSTANCE);
	public static final TreeDecoratorType<DeepRootsDecorator> TYPE = new TreeDecoratorType<>(CODEC);
	private static final int DEPTH = 2;

	@Override
	protected TreeDecoratorType<?> type() {
		return TYPE;
	}

	@Override
	public void place(TreeDecorator.Context context) {
		// logs are sorted bottom to top; before 1.21.2 the dirt placed under the trunk is in this list too, so start at the first real log
		BlockPos base = null;
		for (BlockPos pos : context.logs()) {
			if (context.level().isStateAtPosition(pos, s -> s.is(BlockTags.LOGS))) {
				base = pos;
				break;
			}
		}
		if (base == null)
			return;
		BlockState log = TheDeepForestModBlocks.DEEPWOOD_LOG.get().defaultBlockState();
		for (int i = 1; i <= DEPTH; i++) {
			BlockPos below = base.below(i);
			if (context.level().isStateAtPosition(below, s -> s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(net.minecraft.world.level.block.Blocks.GRAVEL)))
				context.setBlock(below, log);
			else
				break;
		}
	}

	@EventBusSubscriber(modid = "the_deep_forest")
	public static class Registration {
		@SubscribeEvent
		public static void onRegister(RegisterEvent event) {
			event.register(Registries.TREE_DECORATOR_TYPE, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "deep_roots"), () -> TYPE);
		}
	}
}
