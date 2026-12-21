package net.onixary.shapeShifterCurseFabric.integration.jei;

import net.fabricmc.fabric.api.recipe.v1.ingredient.FabricIngredient;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.onixary.shapeShifterCurseFabric.recipes.StoredEnchantmentIngredient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AltarIngredientExamples {
    private AltarIngredientExamples() {}

    public static List<ItemStack> forSlot(Ingredient ingredient, int index) {
        // 各格错开轮播，直观展示同一标签的物品可以混用，不修改配方缓存。
        if (((FabricIngredient) (Object) ingredient).getCustomIngredient() instanceof StoredEnchantmentIngredient stored) {
            return stored.getLevelExamples();
        }
        var matches = List.of(ingredient.getItems());
        if (matches.size() > 1) {
            var examples = new ArrayList<>(matches);
            Collections.rotate(examples, -index);
            return examples;
        }
        return matches;
    }
}
