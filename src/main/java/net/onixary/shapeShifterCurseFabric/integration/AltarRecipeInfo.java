package net.onixary.shapeShifterCurseFabric.integration;

import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.onixary.shapeShifterCurseFabric.blocks.block_entity.AltarBlockEntity;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** JEI 与 REI 共用的祭坛配方说明，不依赖任一查看器。 */
public final class AltarRecipeInfo {
    private AltarRecipeInfo() {}

    public static List<ItemStack> catalystCores() {
        return List.of(
                new ItemStack(RegCustomItem.JUNGLE_CATALYST_CORE),
                new ItemStack(RegCustomItem.WEB_CATALYST_CORE),
                new ItemStack(RegCustomItem.FROST_CATALYST_CORE),
                new ItemStack(RegCustomItem.FOXFIRE_CATALYST_CORE),
                new ItemStack(RegCustomItem.SURGE_CATALYST_CORE),
                new ItemStack(RegCustomItem.DUNE_CATALYST_CORE),
                new ItemStack(RegCustomItem.NIGHT_CATALYST_CORE),
                new ItemStack(RegCustomItem.MORPHSCALE_CATALYST_CORE)
        );
    }

    private static double moondust(AltarRecipe recipe) {
        return (double) recipe.totalFuelUsage() / AltarBlockEntity.getFuelTime(new ItemStack(RegCustomItem.UNTREATED_MOONDUST));
    }

    public static ItemStack fuelStack(AltarRecipe recipe) {
        return new ItemStack(RegCustomItem.UNTREATED_MOONDUST, (int) Math.ceil(moondust(recipe)));
    }

    private static ResourceLocation recipeId(AltarRecipe recipe) {
        var client = Minecraft.getInstance();
        if (client.getConnection() != null) {
            for (var holder : client.getConnection().getRecipeManager().getAllRecipesFor(RecipeUtils.ALTAR_RECIPE)) {
                if (holder.value() == recipe) {
                    return holder.id();
                }
            }
        }
        ResourceLocation serializerId = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        return serializerId != null ? serializerId : ResourceLocation.withDefaultNamespace("unknown");
    }

    public static List<Component> processTooltip(AltarRecipe recipe, @Nullable ResourceLocation advancement) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.shape_shifter_curse.jei.altar.recipe_id", recipeId(recipe).toString()));
        lines.add(Component.translatable("gui.shape_shifter_curse.jei.altar.time", recipe.recipeTime() / 20.0));
        lines.add(Component.translatable("gui.shape_shifter_curse.jei.altar.moondust", moondust(recipe)));
        if (advancement != null) {
            lines.add(Component.translatable("gui.shape_shifter_curse.jei.altar.requires_advancement", advancementName(advancement)));
        }
        return lines;
    }

    private static Component advancementName(ResourceLocation id) {
        var network = Minecraft.getInstance().getConnection();
        if (network != null) {
            var advancement = network.getAdvancements().getTree().get(id);
            if (advancement != null) {
                return advancement.advancement().display().map(DisplayInfo::getTitle)
                        .orElseGet(() -> Component.literal(id.toString()));
            }
        }
        return Component.literal(id.toString());
    }
}
