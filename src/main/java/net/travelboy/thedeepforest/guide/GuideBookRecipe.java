package net.travelboy.thedeepforest.guide;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import vazkii.patchouli.api.PatchouliAPI;

/**
 * The guide book recipe: a Book plus any item tagged the_deep_forest:guide_catalysts, shapeless. The mod item stays in the
 * crafting grid (like the milk bucket when making a cake), so getting the book never costs anything but the Book.
 * Remove data/the_deep_forest/recipes/guide_book.json or edit the tag to change it.
 */
public class GuideBookRecipe extends CustomRecipe {
	public static final String MODID = "the_deep_forest";
	public static final ResourceLocation BOOK = new ResourceLocation(MODID, "field_journal");
	public static final TagKey<Item> CATALYSTS = ItemTags.create(new ResourceLocation(MODID, "guide_catalysts"));

	public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, MODID);
	public static final RegistryObject<RecipeSerializer<GuideBookRecipe>> SERIALIZER = SERIALIZERS.register("guide_book",
			() -> new SimpleCraftingRecipeSerializer<>(GuideBookRecipe::new));

	public static void register(IEventBus modEventBus) {
		SERIALIZERS.register(modEventBus);
	}

	public GuideBookRecipe(ResourceLocation id, CraftingBookCategory category) {
		super(id, category);
	}

	@Override
	public boolean matches(CraftingContainer input, Level level) {
		int books = 0, catalysts = 0;
		for (int i = 0; i < input.getContainerSize(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty())
				continue;
			if (stack.is(Items.BOOK))
				books++;
			else if (stack.is(CATALYSTS))
				catalysts++;
			else
				return false;
		}
		return books == 1 && catalysts == 1;
	}

	@Override
	public ItemStack assemble(CraftingContainer input, RegistryAccess registries) {
		return PatchouliAPI.get().getBookStack(BOOK);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
		NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
		for (int i = 0; i < input.getContainerSize(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.is(CATALYSTS)) {
				ItemStack kept = stack.copy();
				kept.setCount(1);
				remaining.set(i, kept); // the mod item stays in the grid
			} else if (stack.hasCraftingRemainingItem()) {
				remaining.set(i, stack.getCraftingRemainingItem());
			}
		}
		return remaining;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER.get();
	}
}
