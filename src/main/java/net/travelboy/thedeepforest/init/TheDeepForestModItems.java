package net.travelboy.thedeepforest.init;

import net.travelboy.thedeepforest.TheDeepForestMod;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

/** Item registry: every item is the block item of a block in {@link TheDeepForestModBlocks}. */
public class TheDeepForestModItems {
	public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(TheDeepForestMod.MODID);
	public static final DeferredItem<Item> DEEPWOOD_LOG;
	public static final DeferredItem<Item> DEEPWOOD_PLANKS;
	public static final DeferredItem<Item> DEEPWOOD_LEAVES;
	public static final DeferredItem<Item> DEEPWOOD_SAPLING;
	public static final DeferredItem<Item> COMPRESSED_XYLEM;
	public static final DeferredItem<Item> BURNT_COMPRESSED_XYLEM;
	public static final DeferredItem<Item> DEEP_FOREST_PORTAL;
	public static final DeferredItem<Item> DEEPWOOD_SIGN;
	public static final DeferredItem<Item> PORTAL_SIGN;
	public static final DeferredItem<Item> BLACK_TULIP;
	static {
		DEEPWOOD_LOG = block(TheDeepForestModBlocks.DEEPWOOD_LOG);
		DEEPWOOD_PLANKS = block(TheDeepForestModBlocks.DEEPWOOD_PLANKS);
		DEEPWOOD_LEAVES = block(TheDeepForestModBlocks.DEEPWOOD_LEAVES);
		DEEPWOOD_SAPLING = block(TheDeepForestModBlocks.DEEPWOOD_SAPLING);
		COMPRESSED_XYLEM = block(TheDeepForestModBlocks.COMPRESSED_XYLEM);
		BURNT_COMPRESSED_XYLEM = block(TheDeepForestModBlocks.BURNT_COMPRESSED_XYLEM, new Item.Properties().fireResistant());
		DEEP_FOREST_PORTAL = block(TheDeepForestModBlocks.DEEP_FOREST_PORTAL);
		DEEPWOOD_SIGN = signBlock(TheDeepForestModBlocks.DEEPWOOD_SIGN, TheDeepForestModBlocks.DEEPWOOD_WALL_SIGN, new Item.Properties().stacksTo(16));
		PORTAL_SIGN = block(TheDeepForestModBlocks.PORTAL_SIGN, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
		BLACK_TULIP = block(TheDeepForestModBlocks.BLACK_TULIP);
	}

	private static DeferredItem<Item> block(DeferredHolder<Block, Block> block) {
		return block(block, new Item.Properties());
	}

	private static DeferredItem<Item> block(DeferredHolder<Block, Block> block, Item.Properties properties) {
		return REGISTRY.register(block.getId().getPath(), () -> new BlockItem(block.get(), properties));
	}

	private static DeferredItem<Item> signBlock(DeferredHolder<Block, Block> block, DeferredHolder<Block, Block> wallBlock, Item.Properties properties) {
		return REGISTRY.register(block.getId().getPath(), () -> new SignItem(properties, block.get(), wallBlock.get()));
	}
}
