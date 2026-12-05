package net.travelboy.thedeepforest.init;

import net.travelboy.thedeepforest.block.*;
import net.travelboy.thedeepforest.TheDeepForestMod;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.renderer.Sheets;

import java.util.function.Function;

/**
 * Block registry. Also hooks the Deepwood signs up to the vanilla sign block entity and registers their wood type
 * texture on the client.
 */
@EventBusSubscriber(modid = TheDeepForestMod.MODID)
public class TheDeepForestModBlocks {
	public static final DeferredRegister.Blocks REGISTRY = DeferredRegister.createBlocks(TheDeepForestMod.MODID);
	public static final DeferredBlock<Block> DEEPWOOD_LOG;
	public static final DeferredBlock<Block> DEEPWOOD_PLANKS;
	public static final DeferredBlock<Block> DEEPWOOD_LEAVES;
	public static final DeferredBlock<Block> DEEPWOOD_SAPLING;
	public static final DeferredBlock<Block> COMPRESSED_XYLEM;
	public static final DeferredBlock<Block> BURNT_COMPRESSED_XYLEM;
	public static final DeferredBlock<Block> DEEP_FOREST_PORTAL;
	public static final DeferredBlock<Block> CORRUPTING_OBSIDIAN;
	public static final DeferredBlock<Block> DEEPWOOD_SIGN;
	public static final DeferredBlock<Block> DEEPWOOD_WALL_SIGN;
	public static final DeferredBlock<Block> PORTAL_SIGN;
	public static final DeferredBlock<Block> BLACK_TULIP;
	static {
		DEEPWOOD_LOG = register("deepwood_log", DeepwoodLogBlock::new);
		DEEPWOOD_PLANKS = register("deepwood_planks", DeepwoodPlanksBlock::new);
		DEEPWOOD_LEAVES = register("deepwood_leaves", DeepwoodLeavesBlock::new);
		DEEPWOOD_SAPLING = register("deepwood_sapling", DeepwoodSaplingBlock::new);
		COMPRESSED_XYLEM = register("compressed_xylem", CompressedXylemBlock::new);
		BURNT_COMPRESSED_XYLEM = register("burnt_compressed_xylem", BurntCompressedXylemBlock::new);
		DEEP_FOREST_PORTAL = register("deep_forest_portal", DeepForestPortalBlock::new);
		CORRUPTING_OBSIDIAN = register("corrupting_obsidian", CorruptingObsidianBlock::new);
		DEEPWOOD_SIGN = register("deepwood_sign", DeepwoodSignBlock::new);
		DEEPWOOD_WALL_SIGN = register("deepwood_wall_sign", DeepwoodWallSignBlock::new);
		PORTAL_SIGN = register("portal_sign", PortalSignBlock::new);
		BLACK_TULIP = register("black_tulip", BlackTulipBlock::new);
	}

	private static <B extends Block> DeferredBlock<B> register(String name, Function<BlockBehaviour.Properties, ? extends B> supplier) {
		return REGISTRY.register(name, () -> supplier.apply(BlockBehaviour.Properties.of()));
	}

	@EventBusSubscriber(modid = TheDeepForestMod.MODID, value = Dist.CLIENT)
	public static class BlocksClientSideHandler {
		@SubscribeEvent
		public static void clientSetup(FMLClientSetupEvent event) {
			Sheets.addWoodType(TheDeepForestModWoodTypes.DEEPWOOD_SIGN_WOOD_TYPE);
		}
	}

	@SubscribeEvent
	public static void registerSigns(BlockEntityTypeAddBlocksEvent event) {
		event.modify(BlockEntityType.SIGN, DEEPWOOD_SIGN.get(), DEEPWOOD_WALL_SIGN.get());
	}
}
