package net.travelboy.thedeepforest.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.resources.ResourceKey;

import com.mojang.serialization.Lifecycle;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Registry;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Why the "experimental settings" warning appeared:
 * WorldDimensions#checkStability only treats the Overworld, Nether and End as stable. Every other dimension
 * (including ours) is marked Lifecycle.experimental(), which makes the whole world "experimental".
 * Nothing about the Deep Forest's data is experimental (everything else loads as stable), so we tell
 * the check that our own dimension is stable. Other mods' dimensions are left untouched.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
	@Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
	private static void the_deep_forest$markOwnDimensionStable(ResourceKey<LevelStem> key, LevelStem dimension, CallbackInfoReturnable<Lifecycle> cir) {
		if ("the_deep_forest".equals(key.location().getNamespace()))
			cir.setReturnValue(Lifecycle.stable());
	}

	/**
	 * 1.21.1 only (26.1 has no such check): bake() also marks the whole dimension list experimental whenever there are
	 * more than the 3 vanilla dimensions. Don't count ours; a world with any other extra dimension stays experimental.
	 */
	@ModifyArg(method = "bake", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/MappedRegistry;<init>(Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/Lifecycle;)V"), index = 1)
	private Lifecycle the_deep_forest$ignoreOwnDimensionInCount(Lifecycle lifecycle, @Local(argsOnly = true) Registry<LevelStem> registry) {
		if (lifecycle == Lifecycle.stable())
			return lifecycle;
		java.util.Set<ResourceKey<LevelStem>> keys = new java.util.HashSet<>(registry.registryKeySet());
		keys.addAll(((WorldDimensions) (Object) this).dimensions().keySet());
		for (ResourceKey<LevelStem> k : keys) {
			String ns = k.location().getNamespace();
			if (!"minecraft".equals(ns) && !"the_deep_forest".equals(ns))
				return lifecycle;
		}
		return Lifecycle.stable();
	}
}
