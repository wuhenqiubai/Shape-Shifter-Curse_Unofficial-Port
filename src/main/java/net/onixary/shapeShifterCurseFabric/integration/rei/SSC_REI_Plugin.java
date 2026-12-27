package net.onixary.shapeShifterCurseFabric.integration.rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;
import me.shedaniel.rei.plugin.common.displays.brewing.DefaultBrewingDisplay;
import me.shedaniel.rei.forge.REIPluginClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock;
import net.onixary.shapeShifterCurseFabric.custom_ui.AltarCraftUI;
import net.onixary.shapeShifterCurseFabric.integration.AltarRecipeInfo;
import net.onixary.shapeShifterCurseFabric.recipes.BrewingRecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapedRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapelessRecipe;

import java.util.List;

@REIPluginClient
public final class SSC_REI_Plugin implements REIClientPlugin {
    static final CategoryIdentifier<AltarDisplay> ALTAR_SHAPED =
            CategoryIdentifier.of(ShapeShifterCurseFabric.MOD_ID, "altar_shaped");
    static final CategoryIdentifier<AltarDisplay> ALTAR_SHAPELESS =
            CategoryIdentifier.of(ShapeShifterCurseFabric.MOD_ID, "altar_shapeless");

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new AltarCategory(ALTAR_SHAPED));
        registry.add(new AltarCategory(ALTAR_SHAPELESS));
        registry.addWorkstations(ALTAR_SHAPED, EntryStacks.of(RegCustomBlock.ALTAR_BLOCK));
        registry.addWorkstations(ALTAR_SHAPELESS, EntryStacks.of(RegCustomBlock.ALTAR_BLOCK));
        WebComposterCategory.registerCategories(registry);
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            for (var holder : connection.recipes().getSynchronizedRecipes().getAllOfType(RecipeUtils.ALTAR_RECIPE)) {
                registry.add(new AltarDisplay(holder));
            }
        }
        for (var core : AltarRecipeInfo.catalystCores()) {
            registry.add(DefaultInformationDisplay.createFromEntry(EntryStacks.of(core), core.getHoverName())
                    .line(Component.translatable("jei.shape-shifter-curse.catalyst_core.info")));
        }
        WebComposterCategory.registerDisplays(registry);
        registerBrewingDisplays(registry);
    }

    private static void registerBrewingDisplays(DisplayRegistry registry) {
        List<Item> containers = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
        for (BrewingRecipeUtils.DynamicRecipe<Potion> recipe : BrewingRecipeUtils.getPotionRecipes()) {
            if (recipe.input == null || recipe.output == null) {
                continue;
            }
            var ingredient = EntryIngredients.ofIngredient(recipe.ingredient);
            var inputHolder = BuiltInRegistries.POTION.wrapAsHolder(recipe.input);
            var outputHolder = BuiltInRegistries.POTION.wrapAsHolder(recipe.output);
            for (Item container : containers) {
                ItemStack inputStack = PotionContents.createItemStack(container, inputHolder);
                ItemStack outputStack = PotionContents.createItemStack(container, outputHolder);
                registry.add(new DefaultBrewingDisplay(EntryIngredients.of(inputStack), ingredient, EntryIngredients.of(outputStack)));
            }
        }
        for (BrewingRecipeUtils.DynamicRecipe<Item> recipe : BrewingRecipeUtils.getItemRecipes()) {
            if (recipe.input == null || recipe.output == null) {
                continue;
            }
            registry.add(new DefaultBrewingDisplay(
                    EntryIngredients.of(new ItemStack(recipe.input)),
                    EntryIngredients.ofIngredient(recipe.ingredient),
                    EntryIngredients.of(new ItemStack(recipe.output))
            ));
        }
    }

    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerContainerClickArea(AltarCategory.processBar(0, 0), AltarCraftUI.class, ALTAR_SHAPED, ALTAR_SHAPELESS);
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        registry.register(new AltarTransferHandler());
    }
}
