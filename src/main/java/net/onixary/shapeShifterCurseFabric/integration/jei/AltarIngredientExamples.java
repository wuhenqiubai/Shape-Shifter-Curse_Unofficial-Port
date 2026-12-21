package net.onixary.shapeShifterCurseFabric.integration.jei;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.onixary.shapeShifterCurseFabric.recipes.StoredEnchantmentIngredient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AltarIngredientExamples {
    private AltarIngredientExamples() {}

    public static List<ItemStack> forSlot(Ingredient ingredient, int index) {
        if (ingredient.getCustomIngredient() instanceof StoredEnchantmentIngredient stored) {
            return stored.getLevelExamples();
        }
        var matches = ingredient.items().map(item -> item.value().getDefaultInstance()).toList();
        if (matches.size() > 1) {
            var examples = new ArrayList<>(matches);
            Collections.rotate(examples, -index);
            return examples;
        }
        return matches;
    }
}
