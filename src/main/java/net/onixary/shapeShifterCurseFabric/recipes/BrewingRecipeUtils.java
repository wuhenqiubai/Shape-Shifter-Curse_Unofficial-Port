package net.onixary.shapeShifterCurseFabric.recipes;

import com.google.common.collect.Lists;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.onixary.shapeShifterCurseFabric.status_effects.CTPUtils;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// 酿造配方实际上不属于原版配方系统 但是都叫Recipe了 还是放到RecipePackage里吧
public class BrewingRecipeUtils {

	public static class DynamicRecipe<T> {
		public final T input;
		public final Ingredient ingredient;
		public final T output;
		public @Nullable Identifier targetForm;

		public DynamicRecipe(T input, Ingredient ingredient, T output, @Nullable Identifier targetForm) {
			this.input = input;
			this.ingredient = ingredient;
			this.output = output;
			this.targetForm = targetForm;
		}

		public boolean matchesInput(T otherInput) {
			if (input instanceof Holder<?> entry && otherInput instanceof Holder<?> otherEntry) {
				return entry.unwrapKey().equals(otherEntry.unwrapKey()) || entry.value() == otherEntry.value();
			}
			return input.equals(otherInput);
		}
	}

    private static final List<DynamicRecipe<Potion>> POTION_RECIPES = Lists.newArrayList();
    private static final List<DynamicRecipe<Item>> ITEM_RECIPES = Lists.newArrayList();
    private static final List<DynamicRecipe<Potion>> DYNAMIC_POTION_RECIPES = Lists.newArrayList();
    private static final List<DynamicRecipe<Item>> DYNAMIC_ITEM_RECIPES = Lists.newArrayList();

    public static void onLoadDynamicBrewingRecipesStart() {
        POTION_RECIPES.removeAll(DYNAMIC_POTION_RECIPES);
        ITEM_RECIPES.removeAll(DYNAMIC_ITEM_RECIPES);
        DYNAMIC_POTION_RECIPES.clear();
        DYNAMIC_ITEM_RECIPES.clear();
    }

    public static boolean isIngredient(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (DynamicRecipe<Potion> recipe : POTION_RECIPES) {
            if (recipe.ingredient.test(stack)) {
                return true;
            }
        }
        for (DynamicRecipe<Item> recipe : ITEM_RECIPES) {
            if (recipe.ingredient.test(stack)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasMix(ItemStack source, ItemStack reagent) {
        if (source.isEmpty() || reagent.isEmpty()) {
            return false;
        }
        for (DynamicRecipe<Item> recipe : ITEM_RECIPES) {
            if (recipe.matchesInput(source.getItem()) && recipe.ingredient.test(reagent)) {
                return true;
            }
        }
        PotionContents contents = source.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        Holder<Potion> potion = contents.potion().orElse(null);
        if (potion == null) {
            return false;
        }
        for (DynamicRecipe<Potion> recipe : POTION_RECIPES) {
            if (recipe.matchesInput(potion.value()) && recipe.ingredient.test(reagent)) {
                return true;
            }
        }
        return false;
    }

    public static @Nullable ItemStack findResult(ItemStack source, ItemStack reagent) {
        if (source.isEmpty() || reagent.isEmpty()) {
            return null;
        }
        for (DynamicRecipe<Item> recipe : ITEM_RECIPES) {
            if (recipe.matchesInput(source.getItem()) && recipe.ingredient.test(reagent)) {
                PotionContents contents = source.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                Holder<Potion> potionEntry = contents.potion().orElse(null);
                ItemStack out = potionEntry != null
                        ? PotionContents.createItemStack(recipe.output, potionEntry)
                        : new ItemStack(recipe.output);
                applyTargetForm(out, recipe.targetForm);
                return out;
            }
        }
        PotionContents contents = source.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        Holder<Potion> potionEntry = contents.potion().orElse(null);
        if (potionEntry == null) {
            return null;
        }
        Potion potion = potionEntry.value();
        for (DynamicRecipe<Potion> recipe : POTION_RECIPES) {
            if (recipe.matchesInput(potion) && recipe.ingredient.test(reagent)) {
                ItemStack out = PotionContents.createItemStack(source.getItem(), BuiltInRegistries.POTION.wrapAsHolder(recipe.output));
                applyTargetForm(out, recipe.targetForm);
                return out;
            }
        }
        return null;
    }

    private static void applyTargetForm(ItemStack stack, @Nullable Identifier formID) {
        if (formID == null) {
            return;
        }
        CompoundTag nbt = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CTPUtils.setCTPFormIDToNBT(nbt, formID);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
    }

	public static List<DynamicRecipe<Potion>> getPotionRecipes() {
		return POTION_RECIPES;
	}

	public static List<DynamicRecipe<Item>> getItemRecipes() {
		return ITEM_RECIPES;
    }

	public static void onLoadDynamicBrewingRecipesEnd() {
		ShapeShifterCurseFabric.LOGGER.info("Loaded {} dynamic potion recipes and {} dynamic item recipes",
				POTION_RECIPES.size(), ITEM_RECIPES.size());
	}

    public static void registerPotionRecipe(JsonObject recipeJson) {
        registerPotionRecipe(recipeJson, false);
    }

    public static void registerDynamicPotionRecipe(JsonObject recipeJson) {
        registerPotionRecipe(recipeJson, true);
    }

    private static void registerPotionRecipe(JsonObject recipeJson, boolean dynamic) {
        if (recipeJson == null) {
            ShapeShifterCurseFabric.LOGGER.error("recipe json is null");
            return;
        }
        if (!recipeJson.has("type")) {
            ShapeShifterCurseFabric.LOGGER.error("recipe json has no type");
            return;
        }
        if (!recipeJson.has("input") || !recipeJson.has("ingredient") || !recipeJson.has("output")) {
            ShapeShifterCurseFabric.LOGGER.error("recipe json has no input or ingredient or output");
            return;
        }
        Identifier input = Identifier.tryParse(recipeJson.get("input").getAsString());
        Identifier ingredient = Identifier.tryParse(recipeJson.get("ingredient").getAsString());
        Identifier output = Identifier.tryParse(recipeJson.get("output").getAsString());
        Identifier targetForm = null;
        if (recipeJson.has("target_form")) {
            targetForm = Identifier.tryParse(recipeJson.get("target_form").getAsString());
        }
        if (input == null || ingredient == null || output == null) {
            ShapeShifterCurseFabric.LOGGER.error("recipe json has invalid input or ingredient or output");
            return;
        }
        Item ingredientItem = BuiltInRegistries.ITEM.getValue(ingredient);
        Ingredient ingredientObject = Ingredient.of(new ItemLike[]{ingredientItem});
        switch (recipeJson.get("type").getAsString()) {
            case "potion" -> {
                Potion inputPotion = BuiltInRegistries.POTION.getValue(input);
                Potion outputPotion = BuiltInRegistries.POTION.getValue(output);
                DynamicRecipe<Potion> recipe = new DynamicRecipe<>(inputPotion, ingredientObject, outputPotion, targetForm);
                POTION_RECIPES.add(recipe);
                if (dynamic) {
                    DYNAMIC_POTION_RECIPES.add(recipe);
                }
            }
            case "item" -> {
                Item inputItem = BuiltInRegistries.ITEM.getValue(input);
                Item outputItem = BuiltInRegistries.ITEM.getValue(output);
                DynamicRecipe<Item> recipe = new DynamicRecipe<>(inputItem, ingredientObject, outputItem, targetForm);
                ITEM_RECIPES.add(recipe);
                if (dynamic) {
                    DYNAMIC_ITEM_RECIPES.add(recipe);
                }
            }
        }
        return;
    }
}