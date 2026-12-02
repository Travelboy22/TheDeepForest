package net.travelboy.thedeepforest.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 1.21.1 only (not needed in the 26.1 original): besides WorldDimensions#checkStability (see WorldDimensionsMixin),
 * 1.21.1 marks every worldgen entry loaded from a non-vanilla data pack (our biome, dimension type, noise settings,
 * features, ...) as Lifecycle.experimental(), which also makes the world "experimental" and shows the
 * "Worlds using Experimental Settings are not supported" screen when opening it. Our own entries are marked stable;
 * other mods' entries are left untouched.
 */
@Mixin(RegistryDataLoader.class)
public abstract class RegistryDataLoaderMixin {
	@ModifyVariable(method = "loadElementFromResource", at = @At("HEAD"), argsOnly = true)
	private static RegistrationInfo the_deep_forest$markOwnEntriesStable(RegistrationInfo info, @Local(argsOnly = true) ResourceKey<?> key) {
		if ("the_deep_forest".equals(key.location().getNamespace()) && info.lifecycle() != Lifecycle.stable())
			return new RegistrationInfo(info.knownPackInfo(), Lifecycle.stable());
		return info;
	}
}
