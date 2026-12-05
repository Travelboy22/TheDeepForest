package net.travelboy.thedeepforest.init;

import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import net.travelboy.thedeepforest.TheDeepForestMod;
import net.travelboy.thedeepforest.custom.DeepRootsDecorator;
import net.travelboy.thedeepforest.custom.TrimLooseLeavesDecorator;

/** Registers the tree decorators used by the deepwood tree (worldgen/configured_feature/deepwood_tree.json). */
public class TheDeepForestModTreeDecorators {
	public static final DeferredRegister<TreeDecoratorType<?>> REGISTRY = DeferredRegister.create(Registries.TREE_DECORATOR_TYPE, TheDeepForestMod.MODID);
	public static final RegistryObject<TreeDecoratorType<DeepRootsDecorator>> DEEP_ROOTS = REGISTRY.register("deep_roots", () -> DeepRootsDecorator.TYPE);
	public static final RegistryObject<TreeDecoratorType<TrimLooseLeavesDecorator>> TRIM_LOOSE_LEAVES = REGISTRY.register("trim_loose_leaves", () -> TrimLooseLeavesDecorator.TYPE);
}
