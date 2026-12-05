package net.travelboy.thedeepforest.init;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Block tags that let datapacks and modpacks change how portals are built
 * (files in data/the_deep_forest/tags/block/):
 * <ul>
 * <li>{@code the_deep_forest:portal_frame}: blocks that count as a portal frame (default: Burnt Compressed Xylem).</li>
 * <li>{@code the_deep_forest:portal_igniters}: blocks that corrupt into a portal when they fill a frame (default: obsidian).</li>
 * </ul>
 */
public final class TheDeepForestModTags {
	public static final TagKey<Block> PORTAL_FRAME = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "portal_frame"));
	public static final TagKey<Block> PORTAL_IGNITERS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("the_deep_forest", "portal_igniters"));

	private TheDeepForestModTags() {
	}

	/** The block used for frames the mod builds itself (arrival portals): Burnt Compressed Xylem while it is in the tag, else the tag's first block. */
	public static Block frameBlock() {
		return preferred(PORTAL_FRAME, TheDeepForestModBlocks.BURNT_COMPRESSED_XYLEM.get());
	}

	/** What an interrupted corruption turns back into: obsidian while it is in the igniters tag, else the tag's first block. */
	public static Block igniterBlock() {
		return preferred(PORTAL_IGNITERS, Blocks.OBSIDIAN);
	}

	private static Block preferred(TagKey<Block> tag, Block preferred) {
		if (preferred.defaultBlockState().is(tag))
			return preferred;
		return BuiltInRegistries.BLOCK.getTag(tag).flatMap(set -> set.stream().findFirst()).map(Holder::value).orElse(preferred);
	}
}
