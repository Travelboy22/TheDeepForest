package net.travelboy.thedeepforest.mixin;

import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.entity.Display;

import com.mojang.math.Transformation;

/** Display's setters are private; the portal labels need them (works with obfuscated names in production via the refmap). */
@Mixin(Display.class)
public interface DisplayAccessor {
	@Invoker("setTransformation")
	void the_deep_forest$setTransformation(Transformation transformation);

	@Invoker("setBillboardConstraints")
	void the_deep_forest$setBillboardConstraints(Display.BillboardConstraints constraints);

	@Invoker("setViewRange")
	void the_deep_forest$setViewRange(float range);
}
