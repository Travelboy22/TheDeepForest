package net.travelboy.thedeepforest.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.resources.ResourceKey;

import com.mojang.serialization.Lifecycle;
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

	/** The registry passed to the current bake() call on this thread (for the count check below). */
	private static final ThreadLocal<Registry<LevelStem>> the_deep_forest$bakeInput = new ThreadLocal<>();

	@Inject(method = "bake", at = @At("HEAD"))
	private void the_deep_forest$rememberBakeInput(Registry<LevelStem> registry, CallbackInfoReturnable<WorldDimensions.Complete> cir) {
		the_deep_forest$bakeInput.set(registry);
	}

	/**
	 * 1.20.1 only (26.1 has no such check): bake() also marks the whole dimension list experimental whenever there are
	 * more than the 3 vanilla dimensions. Don't count ours; a world with any other extra dimension stays experimental.
	 */
	@ModifyArg(method = "bake", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/MappedRegistry;<init>(Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/Lifecycle;)V"), index = 1)
	private Lifecycle the_deep_forest$ignoreOwnDimensionInCount(Lifecycle lifecycle) {
		Registry<LevelStem> registry = the_deep_forest$bakeInput.get();
		the_deep_forest$bakeInput.remove();
		if (lifecycle == Lifecycle.stable() || registry == null)
			return lifecycle;
		java.util.Set<ResourceKey<LevelStem>> keys = new java.util.HashSet<>(registry.registryKeySet());
		keys.addAll(((WorldDimensions) (Object) this).dimensions().registryKeySet());
		for (ResourceKey<LevelStem> k : keys) {
			String ns = k.location().getNamespace();
			if (!"minecraft".equals(ns) && !"the_deep_forest".equals(ns))
				return lifecycle;
		}
		return Lifecycle.stable();
	}
}
