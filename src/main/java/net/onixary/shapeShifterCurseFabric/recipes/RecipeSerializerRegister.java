package net.onixary.shapeShifterCurseFabric.recipes;

import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapedRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapelessRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.BuiltinAltarRecipe;

public class RecipeSerializerRegister {
    public static RecipeSerializer<MorphScaleUpgradeRecipe> MORPH_SCALE_UPGRADE = register(ShapeShifterCurseFabric.identifier("morph_scale_upgrade"), new MorphScaleUpgradeRecipe.Serializer());
    public static RecipeSerializer<AltarShapedRecipe> ALTAR_SHAPED_RECIPE = register(ShapeShifterCurseFabric.identifier("altar_shaped"), new AltarShapedRecipe.Serializer());
    public static RecipeSerializer<AltarShapelessRecipe> ALTAR_SHAPELESS_RECIPE = register(ShapeShifterCurseFabric.identifier("altar_shapeless"), new AltarShapelessRecipe.Serializer());
    public static RecipeSerializer<BuiltinAltarRecipe> BUILTIN_ALTAR_RECIPE = register(ShapeShifterCurseFabric.identifier("builtin_altar"), new BuiltinAltarRecipe.Serializer());

    public static void register() {
        MORPH_SCALE_UPGRADE.toString();
        ALTAR_SHAPED_RECIPE.toString();
        ALTAR_SHAPELESS_RECIPE.toString();
        BUILTIN_ALTAR_RECIPE.toString();
        CustomIngredientSerializer.register(StoredEnchantmentIngredient.SERIALIZER);
        RecipeSynchronization.synchronizeRecipeSerializer(MORPH_SCALE_UPGRADE);
        RecipeSynchronization.synchronizeRecipeSerializer(ALTAR_SHAPED_RECIPE);
        RecipeSynchronization.synchronizeRecipeSerializer(ALTAR_SHAPELESS_RECIPE);
        RecipeSynchronization.synchronizeRecipeSerializer(BUILTIN_ALTAR_RECIPE);
    }

    public static <S extends RecipeSerializer<T>, T extends Recipe<?>> S register(Identifier id, S serializer) {
        return (S)(Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, serializer));
    };
}
