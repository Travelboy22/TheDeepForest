package net.travelboy.thedeepforest.mixin;

import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.entity.Display;
import net.minecraft.network.chat.Component;

@Mixin(Display.TextDisplay.class)
public interface TextDisplayAccessor {
	@Invoker("setText")
	void the_deep_forest$setText(Component text);

	@Invoker("setLineWidth")
	void the_deep_forest$setLineWidth(int width);

	@Invoker("setBackgroundColor")
	void the_deep_forest$setBackgroundColor(int color);

	@Invoker("setFlags")
	void the_deep_forest$setFlags(byte flags);
}
