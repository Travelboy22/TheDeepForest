package net.travelboy.thedeepforest.mixin;

import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;

import java.util.Set;

/** Lets the Deepwood signs use the vanilla sign block entity (NeoForge has BlockEntityTypeAddBlocksEvent for this; 1.20.1 Forge doesn't). */
@Mixin(BlockEntityType.class)
public interface BlockEntityTypeAccessor {
	@Accessor("validBlocks")
	Set<Block> the_deep_forest$getValidBlocks();

	@Mutable
	@Accessor("validBlocks")
	void the_deep_forest$setValidBlocks(Set<Block> blocks);
}
