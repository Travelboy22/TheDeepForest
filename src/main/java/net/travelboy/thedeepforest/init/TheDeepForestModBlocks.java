package net.travelboy.thedeepforest.init;

import net.travelboy.thedeepforest.mixin.BlockEntityTypeAccessor;
import net.travelboy.thedeepforest.block.*;
import net.travelboy.thedeepforest.TheDeepForestMod;

import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.renderer.Sheets;

import java.util.function.Function;
import java.util.HashSet;
import java.util.Set;

/**
 * Block registry. Also hooks the Deepwood signs up to the vanilla sign block entity and registers their wood type
 * texture on the client.
 */
@Mod.EventBusSubscriber(modid = TheDeepForestMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class TheDeepForestModBlocks {
	public static final DeferredRegister<Block> REGISTRY = DeferredRegister.create(ForgeRegistries.BLOCKS, TheDeepForestMod.MODID);
	public static final RegistryObject<Block> DEEPWOOD_LOG;
	public static final RegistryObject<Block> DEEPWOOD_PLANKS;
	public static final RegistryObject<Block> DEEPWOOD_LEAVES;
	public static final RegistryObject<Block> DEEPWOOD_SAPLING;
	public static final RegistryObject<Block> COMPRESSED_XYLEM;
	public static final RegistryObject<Block> BURNT_COMPRESSED_XYLEM;
	public static final RegistryObject<Block> DEEP_FOREST_PORTAL;
	public static final RegistryObject<Block> CORRUPTING_OBSIDIAN;
	public static final RegistryObject<Block> DEEPWOOD_SIGN;
	public static final RegistryObject<Block> DEEPWOOD_WALL_SIGN;
	public static final RegistryObject<Block> PORTAL_SIGN;
	public static final RegistryObject<Block> BLACK_TULIP;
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

	private static RegistryObject<Block> register(String name, Function<BlockBehaviour.Properties, ? extends Block> supplier) {
		return REGISTRY.register(name, () -> supplier.apply(BlockBehaviour.Properties.of()));
	}

	@Mod.EventBusSubscriber(modid = TheDeepForestMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static class BlocksClientSideHandler {
		@SubscribeEvent
		public static void clientSetup(FMLClientSetupEvent event) {
			event.enqueueWork(() -> Sheets.addWoodType(TheDeepForestModWoodTypes.DEEPWOOD_SIGN_WOOD_TYPE));
		}
	}

	/** Lets the vanilla sign block entity accept the Deepwood signs (1.20.1 has no event for this). */
	@SubscribeEvent
	public static void registerSigns(FMLCommonSetupEvent event) {
		event.enqueueWork(() -> {
			BlockEntityTypeAccessor sign = (BlockEntityTypeAccessor) BlockEntityType.SIGN;
			Set<Block> blocks = new HashSet<>(sign.the_deep_forest$getValidBlocks());
			blocks.add(DEEPWOOD_SIGN.get());
			blocks.add(DEEPWOOD_WALL_SIGN.get());
			sign.the_deep_forest$setValidBlocks(blocks);
		});
	}
}
