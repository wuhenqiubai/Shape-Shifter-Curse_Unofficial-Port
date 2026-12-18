package net.onixary.shapeShifterCurseFabric.integration.jei;

import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.onixary.shapeShifterCurseFabric.custom_ui.AltarCraftUIHandler;
import net.onixary.shapeShifterCurseFabric.custom_ui.RegMenuType;
import net.onixary.shapeShifterCurseFabric.recipes.altar.AltarShapedRecipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AltarShapedTransferHandler implements IRecipeTransferHandler<AltarCraftUIHandler, AltarShapedRecipe> {

    private final IRecipeTransferHandlerHelper transferHelper;

    public AltarShapedTransferHandler(IRecipeTransferHandlerHelper transferHelper) {
        this.transferHelper = transferHelper;
    }

    @Override
    public @NotNull Class<? extends AltarCraftUIHandler> getContainerClass() {
        return AltarCraftUIHandler.class;
    }

    @Override
    public @NotNull Optional<MenuType<AltarCraftUIHandler>> getMenuType() {
        return Optional.of(RegMenuType.AltarCraftUI);
    }

    @Override
    public @NotNull RecipeType<AltarShapedRecipe> getRecipeType() {
        return SSC_JEI_Plugin.ALTAR_SHAPED;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            @NotNull AltarCraftUIHandler container,
            @NotNull AltarShapedRecipe recipe,
            @NotNull IRecipeSlotsView recipeSlots,
            @NotNull Player player,
            boolean maxTransfer,
            boolean doTransfer) {

        List<Ingredient> ingredients = new ArrayList<>();
        for (int row = 0; row < recipe.pattern.height(); row++) {
            for (int col = 0; col < recipe.pattern.width(); col++) {
                recipe.pattern.ingredients().get(col + row * recipe.pattern.width()).ifPresent(ingredients::add);
            }
        }

        if (!doTransfer) {
            List<IRecipeSlotView> inputSlotViews = recipeSlots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missingSlots = new ArrayList<>();
            int cells = recipe.pattern.width() * recipe.pattern.height();
            for (int i = 0; i < cells; i++) {
                Optional<Ingredient> optional = recipe.pattern.ingredients().get(i);
                if (optional.isPresent() && !optional.get().isEmpty() && countInPlayer(container, optional.get()) <= 0 && i < inputSlotViews.size()) {
                    missingSlots.add(inputSlotViews.get(i));
                }
            }
            if (recipe.catalyst != null && !recipe.catalyst.isEmpty() && countInPlayer(container, recipe.catalyst) <= 0 && 9 < inputSlotViews.size()) {
                missingSlots.add(inputSlotViews.get(9));
            }
            if (!missingSlots.isEmpty()) {
                // 坏消息 EMI的JEI兼容的SlotView中的位置固定为0,0 挺抽象的Bug 修复的Mod在1.20.1Fabric环境下没有 在SSC里给EMI修Bug感觉有点多管闲事 还是这么写吧
                if (JEI_Utils.isEMILoaded) {
                    return transferHelper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), new ArrayList<>());
                }
                return transferHelper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missingSlots);
            }
            return null;
        }

        Minecraft client = Minecraft.getInstance();
        MultiPlayerGameMode im = client.gameMode;
        if (im == null) {
            return transferHelper.createInternalError();
        }

        int syncId = container.containerId;
        clearAltarSlots(container, im, player, syncId);

        List<Integer> targetSlots = new ArrayList<>();
        for (int row = 0; row < recipe.pattern.height(); row++) {
            for (int col = 0; col < recipe.pattern.width(); col++) {
                Optional<Ingredient> ing = recipe.pattern.ingredients().get(col + row * recipe.pattern.width());
                if (ing.isEmpty()) {
                    continue;
                }
                targetSlots.add(col + row * 3);
            }
        }

        int count = maxTransfer ? calcMaxCount(container, ingredients) : 1;

        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ing = ingredients.get(i);
            if (!ing.isEmpty()) {
                moveNTo(container, im, player, syncId, ing, targetSlots.get(i), count);
            }
        }
        if (recipe.catalyst != null) {
            moveNTo(container, im, player, syncId, recipe.catalyst, 9, 1);
        }

        return null;
    }

    private void clearAltarSlots(AltarCraftUIHandler container, MultiPlayerGameMode im, Player player, int syncId) {
        for (int i = 0; i <= 9; i++) {
            Slot slot = container.getSlot(i);
            if (slot.hasItem()) {
                im.handleContainerInput(syncId, i, 0, ContainerInput.PICKUP, player);
                int emptyPlayerSlot = findEmptyPlayerSlot(container);
                if (emptyPlayerSlot != -1) {
                    im.handleContainerInput(syncId, emptyPlayerSlot, 0, ContainerInput.PICKUP, player);
                } else {
                    im.handleContainerInput(syncId, -999, 0, ContainerInput.PICKUP, player);
                }
            }
        }
    }

    private int findEmptyPlayerSlot(AltarCraftUIHandler container) {
        for (int i = 12; i < 48; i++) {
            if (!container.getSlot(i).hasItem()) {
                return i;
            }
        }
        return -1;
    }

    private int calcMaxCount(AltarCraftUIHandler container, List<Ingredient> ingredients) {
        int min = 64;
        for (Ingredient ing : ingredients) {
            if (ing.isEmpty()) continue;
            min = Math.min(min, countInPlayer(container, ing));
        }
        return min;
    }

    private int countInPlayer(AltarCraftUIHandler container, Ingredient ing) {
        int count = 0;
        for (int i = 12; i < 48; i++) {
            ItemStack stack = container.getSlot(i).getItem();
            if (!stack.isEmpty() && ing.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private void moveNTo(AltarCraftUIHandler container, MultiPlayerGameMode im,
                         Player player, int syncId, Ingredient ing, int targetSlot, int n) {
        if (n <= 0) {
            return;
        }
        int remaining = n;
        for (int i = 12; i < 48 && remaining > 0; i++) {
            Slot slot = container.getSlot(i);
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !ing.test(stack)) {
                continue;
            }
            int available = stack.getCount();
            int take = Math.min(remaining, available);

            im.handleContainerInput(syncId, i, 0, ContainerInput.PICKUP, player);

            if (take == available) {
                im.handleContainerInput(syncId, targetSlot, 0, ContainerInput.PICKUP, player);
            } else {
                for (int j = 0; j < take; j++) {
                    im.handleContainerInput(syncId, targetSlot, 1, ContainerInput.PICKUP, player);
                }
                im.handleContainerInput(syncId, i, 0, ContainerInput.PICKUP, player);
            }

            remaining -= take;
        }
    }
}