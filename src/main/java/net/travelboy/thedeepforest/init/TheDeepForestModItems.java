package net.travelboy.thedeepforest.init;

import net.travelboy.thedeepforest.TheDeepForestMod;

import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

/** Item registry: every item is the block item of a block in {@link TheDeepForestModBlocks}. */
public class TheDeepForestModItems {
	public static final DeferredRegister<Item> REGISTRY = DeferredRegister.create(ForgeRegistries.ITEMS, TheDeepForestMod.MODID);
	public static final RegistryObject<Item> DEEPWOOD_LOG;
	public static final RegistryObject<Item> DEEPWOOD_PLANKS;
	public static final RegistryObject<Item> DEEPWOOD_LEAVES;
	public static final RegistryObject<Item> DEEPWOOD_SAPLING;
	public static final RegistryObject<Item> COMPRESSED_XYLEM;
	public static final RegistryObject<Item> BURNT_COMPRESSED_XYLEM;
	public static final RegistryObject<Item> DEEP_FOREST_PORTAL;
	public static final RegistryObject<Item> DEEPWOOD_SIGN;
	public static final RegistryObject<Item> PORTAL_SIGN;
	public static final RegistryObject<Item> BLACK_TULIP;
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

	private static RegistryObject<Item> block(RegistryObject<Block> block) {
		return block(block, new Item.Properties());
	}

	private static RegistryObject<Item> block(RegistryObject<Block> block, Item.Properties properties) {
		return REGISTRY.register(block.getId().getPath(), () -> new BlockItem(block.get(), properties));
	}

	private static RegistryObject<Item> signBlock(RegistryObject<Block> block, RegistryObject<Block> wallBlock, Item.Properties properties) {
		return REGISTRY.register(block.getId().getPath(), () -> new SignItem(properties, block.get(), wallBlock.get()));
	}
}
