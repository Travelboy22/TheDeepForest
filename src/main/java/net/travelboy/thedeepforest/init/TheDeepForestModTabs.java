package net.travelboy.thedeepforest.init;

import net.travelboy.thedeepforest.TheDeepForestMod;

import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;

/** The mod's creative tab, plus a few blocks added to the vanilla Building Blocks and Natural Blocks tabs. */
@Mod.EventBusSubscriber(modid = TheDeepForestMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class TheDeepForestModTabs {
	public static final DeferredRegister<CreativeModeTab> REGISTRY = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TheDeepForestMod.MODID);
	public static final RegistryObject<CreativeModeTab> THE_DEEP_FOREST_TAB = REGISTRY.register("the_deep_forest_tab",
			() -> CreativeModeTab.builder().title(Component.translatable("item_group.the_deep_forest.the_deep_forest_tab")).icon(() -> new ItemStack(TheDeepForestModBlocks.DEEP_FOREST_PORTAL.get())).displayItems((parameters, tabData) -> {
				tabData.accept(TheDeepForestModBlocks.DEEPWOOD_LOG.get().asItem());
				tabData.accept(TheDeepForestModBlocks.DEEPWOOD_PLANKS.get().asItem());
				tabData.accept(TheDeepForestModBlocks.DEEPWOOD_SAPLING.get().asItem());
				tabData.accept(TheDeepForestModBlocks.COMPRESSED_XYLEM.get().asItem());
				tabData.accept(TheDeepForestModBlocks.BURNT_COMPRESSED_XYLEM.get().asItem());
				tabData.accept(TheDeepForestModBlocks.DEEPWOOD_SIGN.get().asItem());
				tabData.accept(TheDeepForestModBlocks.PORTAL_SIGN.get().asItem());
				tabData.accept(TheDeepForestModBlocks.BLACK_TULIP.get().asItem());
			}).build());

	@SubscribeEvent
	public static void buildTabContentsVanilla(BuildCreativeModeTabContentsEvent tabData) {
		if (tabData.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
			tabData.accept(TheDeepForestModBlocks.DEEPWOOD_LOG.get().asItem());
			tabData.accept(TheDeepForestModBlocks.DEEPWOOD_PLANKS.get().asItem());
			tabData.accept(TheDeepForestModBlocks.COMPRESSED_XYLEM.get().asItem());
			tabData.accept(TheDeepForestModBlocks.BURNT_COMPRESSED_XYLEM.get().asItem());
		} else if (tabData.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
			tabData.accept(TheDeepForestModBlocks.DEEPWOOD_LEAVES.get().asItem());
			tabData.accept(TheDeepForestModBlocks.DEEPWOOD_SAPLING.get().asItem());
		}
	}
}