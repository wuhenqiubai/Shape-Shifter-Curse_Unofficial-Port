package net.onixary.shapeShifterCurseFabric.integration.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.vanilla.IJeiBrewingRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.blocks.RegCustomBlock;
import net.onixary.shapeShifterCurseFabric.integration.AltarRecipeInfo;
import net.onixary.shapeShifterCurseFabric.recipes.BrewingRecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.RecipeUtils;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapedRecipe;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapelessRecipe;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@JeiPlugin
public class SSC_JEI_Plugin implements IModPlugin {
    public static final RecipeType<WebComposterRecipe> WEB_COMPOSTING = RecipeType.create(ShapeShifterCurseFabric.MOD_ID, "web_compostable", WebComposterRecipe.class);
    public static final RecipeType<AltarShapedRecipe> ALTAR_SHAPED = RecipeType.create(ShapeShifterCurseFabric.MOD_ID, "altar_shaped", AltarShapedRecipe.class);
    public static final RecipeType<AltarShapelessRecipe> ALTAR_SHAPELESS = RecipeType.create(ShapeShifterCurseFabric.MOD_ID, "altar_shapeless", AltarShapelessRecipe.class);

    private static IJeiRuntime jeiRuntime;

    @Override
    public void onRuntimeAvailable(@NotNull IJeiRuntime jeiRuntime) {
        SSC_JEI_Plugin.jeiRuntime = jeiRuntime;
    }

    public static IJeiRuntime getJeiRuntime() {
        return jeiRuntime;
    }

    @Override
    public @NotNull Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("shape-shifter-curse", "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new WebComposterCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new AltarShapedCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new AltarShapelessCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addItemStackInfo(AltarRecipeInfo.catalystCores(), Component.translatable("jei.shape-shifter-curse.catalyst_core.info"));

        IIngredientManager ingredientManager = registration.getIngredientManager();
        registration.addRecipes(WEB_COMPOSTING, WebComposterRecipe.getRecipes(ingredientManager));
        registerBrewingRecipes(registration);

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.getConnection() == null) {
            return;
        }
        MinecraftServer server = client.getSingleplayerServer();
        if (server == null) {
            return;
        }
        RecipeManager rm = server.getRecipeManager();
        List<AltarRecipe> all = rm.getRecipes().stream()
                .map(RecipeHolder::value)
                .filter(r -> r instanceof AltarRecipe)
                .map(r -> (AltarRecipe) r)
                .toList();

        List<AltarShapedRecipe> shaped = all.stream()
                .filter(r -> r instanceof AltarShapedRecipe)
                .map(r -> (AltarShapedRecipe) r)
                .toList();
        List<AltarShapelessRecipe> shapeless = all.stream()
                .filter(r -> r instanceof AltarShapelessRecipe)
                .map(r -> (AltarShapelessRecipe) r)
                .toList();

        registration.addRecipes(ALTAR_SHAPED, shaped);
        registration.addRecipes(ALTAR_SHAPELESS, shapeless);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(RegCustomBlock.ALTAR_BLOCK), ALTAR_SHAPED, ALTAR_SHAPELESS);
    }

    private static void registerBrewingRecipes(IRecipeRegistration registration) {
        List<BrewingRecipeUtils.DynamicRecipe<Potion>> source = BrewingRecipeUtils.getPotionRecipes();
        if (source.isEmpty()) {
            return;
        }
        IVanillaRecipeFactory factory = registration.getVanillaRecipeFactory();
        List<IJeiBrewingRecipe> recipes = new ArrayList<>();
        List<Item> containers = List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
        for (BrewingRecipeUtils.DynamicRecipe<Potion> recipe : source) {
            if (recipe.input == null || recipe.output == null) {
                continue;
            }
            Identifier inputId = BuiltInRegistries.POTION.getKey(recipe.input);
            Identifier outputId = BuiltInRegistries.POTION.getKey(recipe.output);
            if (inputId == null || outputId == null) {
                continue;
            }
            List<ItemStack> ingredients = recipe.ingredient.items()
                    .map(holder -> new ItemStack(holder.value()))
                    .toList();
            if (ingredients.isEmpty()) {
                continue;
            }
            Holder<Potion> inputHolder = BuiltInRegistries.POTION.wrapAsHolder(recipe.input);
            Holder<Potion> outputHolder = BuiltInRegistries.POTION.wrapAsHolder(recipe.output);
            for (Item container : containers) {
                Identifier containerId = BuiltInRegistries.ITEM.getKey(container);
                if (containerId == null) {
                    continue;
                }
                ItemStack inputStack = PotionContents.createItemStack(container, inputHolder);
                ItemStack outputStack = PotionContents.createItemStack(container, outputHolder);
                Identifier uid = Identifier.fromNamespaceAndPath(
                        ShapeShifterCurseFabric.MOD_ID,
                        "jei/brewing/" + containerId.getPath() + "/" + inputId.getPath() + "_to_" + outputId.getPath()
                );
                recipes.add(factory.createBrewingRecipe(ingredients, inputStack, outputStack, uid));
            }
        }
        if (!recipes.isEmpty()) {
            registration.addRecipes(RecipeTypes.BREWING, recipes);
        }
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new AltarShapedTransferHandler(registration.getTransferHelper()), ALTAR_SHAPED);
        registration.addRecipeTransferHandler(new AltarShapelessTransferHandler(registration.getTransferHelper()), ALTAR_SHAPELESS);
    }
}
