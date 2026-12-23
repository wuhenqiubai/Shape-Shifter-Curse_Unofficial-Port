package net.onixary.shapeShifterCurseFabric.integration.rei;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.onixary.shapeShifterCurseFabric.integration.AltarRecipeInfo;
import net.onixary.shapeShifterCurseFabric.integration.jei.AltarIngredientExamples;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapedRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapelessRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

final class AltarDisplay extends BasicDisplay {
    private final AltarRecipe recipe;
    private final List<Optional<Ingredient>> ingredients;
    final @Nullable Identifier requireAdvancement;

    AltarDisplay(RecipeHolder<? extends AltarRecipe> holder) {
        this(holder.id().identifier(), holder.value(), grid(holder.value()), advancement(holder.value()));
    }

    private AltarDisplay(Identifier id, AltarRecipe recipe, List<Optional<Ingredient>> ingredients, @Nullable Identifier advancement) {
        super(inputs(recipe, ingredients), List.of(EntryIngredients.of(output(recipe))),
                Optional.of(id));
        this.recipe = recipe;
        this.ingredients = ingredients;
        this.requireAdvancement = advancement;
    }

    private static ItemStack output(AltarRecipe recipe) {
        if (recipe instanceof AltarShapedRecipe shaped) return shaped.output.create();
        if (recipe instanceof AltarShapelessRecipe shapeless) return shapeless.output.create();
        return ItemStack.EMPTY;
    }

    private static @Nullable Identifier advancement(AltarRecipe recipe) {
        if (recipe instanceof AltarShapedRecipe shaped) return shaped.requireAdvancement;
        if (recipe instanceof AltarShapelessRecipe shapeless) return shapeless.requireAdvancement;
        return null;
    }

    // 与祭坛槽位号一致：0–8 为材料，9 为催化剂。燃料单独展示，不参与自动填充。
    private static List<Optional<Ingredient>> grid(AltarRecipe recipe) {
        int width = recipe instanceof AltarShapedRecipe shaped ? shaped.pattern.width() : 3;
        Ingredient catalyst = recipe instanceof AltarShapedRecipe shaped ? shaped.catalyst
                : recipe instanceof AltarShapelessRecipe shapeless ? shapeless.catalyst : null;
        List<Optional<Ingredient>> slots = new ArrayList<>(Collections.nCopies(10, Optional.empty()));
        List<Optional<Ingredient>> input = recipe instanceof AltarShapedRecipe shaped ? shaped.pattern.ingredients()
                : recipe instanceof AltarShapelessRecipe shapeless ? shapeless.input.stream().map(Optional::of).toList()
                : List.of();
        for (int i = 0; i < input.size(); i++) {
            slots.set(i / width * 3 + i % width, input.get(i));
        }
        if (catalyst != null) slots.set(9, Optional.of(catalyst));
        return List.copyOf(slots);
    }

    private static List<EntryIngredient> inputs(AltarRecipe recipe, List<Optional<Ingredient>> ingredients) {
        List<EntryIngredient> entries = new ArrayList<>();
        for (int i = 0; i < ingredients.size(); i++) {
            var ingredient = ingredients.get(i);
            entries.add(ingredient.isEmpty() ? EntryIngredient.empty()
                    : EntryIngredients.ofItemStacks(AltarIngredientExamples.forSlot(ingredient.get(), i)));
        }
        entries.add(recipe.totalFuelUsage() > 0 ? EntryIngredients.of(AltarRecipeInfo.fuelStack(recipe)) : EntryIngredient.empty());
        return entries;
    }

    AltarRecipe recipe() {
        return recipe;
    }

    List<Optional<Ingredient>> ingredients() {
        return ingredients;
    }

    @Override
    public CategoryIdentifier<AltarDisplay> getCategoryIdentifier() {
        return recipe instanceof AltarShapedRecipe ? SSC_REI_Plugin.ALTAR_SHAPED : SSC_REI_Plugin.ALTAR_SHAPELESS;
    }

    @Override
    public @Nullable DisplaySerializer<? extends me.shedaniel.rei.api.common.display.Display> getSerializer() {
        return null;
    }
}
