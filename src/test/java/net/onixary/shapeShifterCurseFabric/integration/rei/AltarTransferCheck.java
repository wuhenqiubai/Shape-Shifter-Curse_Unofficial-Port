package net.onixary.shapeShifterCurseFabric.integration.rei;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.onixary.shapeShifterCurseFabric.custom_ui.AltarCraftUIHandler;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;

public final class AltarTransferCheck {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void maximumBatchesReserveTheCatalyst(GameTestHelper context) {
        var player = context.makeMockPlayer(GameType.SURVIVAL);
        var menu = AltarCraftUIHandler.createMenu(1, player.getInventory());
        var ingredients = NonNullList.withSize(10, Ingredient.EMPTY);
        ingredients.set(0, Ingredient.of(Items.COPPER_INGOT, Items.IRON_INGOT));
        ingredients.set(3, Ingredient.of(Items.COPPER_INGOT));
        ingredients.set(9, Ingredient.of(Items.IRON_INGOT));
        menu.getSlot(10).set(new ItemStack(RegCustomItem.UNTREATED_MOONDUST, 5));
        menu.getSlot(11).set(new ItemStack(Items.IRON_INGOT, 12));
        menu.getSlot(12).set(new ItemStack(Items.COPPER_INGOT, 3));
        menu.getSlot(13).set(new ItemStack(Items.IRON_INGOT, 4));

        var plan = AltarTransferPlan.create(menu, ingredients, true);
        context.assertTrue(!plan.clicks().isEmpty() && menu.getSlot(0).getItem().isEmpty(), "Preview must not move items");
        for (var click : plan.clicks()) {
            menu.clicked(click.slot(), click.button(), ClickType.PICKUP, player);
        }
        for (int slot : new int[]{0, 3, 9}) {
            var stack = menu.getSlot(slot).getItem();
            context.assertTrue(ingredients.get(slot).test(stack) && stack.getCount() == (slot == 9 ? 1 : 3),
                    "Expected three crafts sharing a single catalyst, slot " + slot);
        }
        context.assertTrue(menu.getSlot(10).getItem().getCount() == 5 && menu.getSlot(11).getItem().getCount() == 12
                && menu.getCarried().isEmpty(), "Fuel, output and cursor must be untouched");
        context.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void failedTransfersNeverClick(GameTestHelper context) {
        var menu = AltarCraftUIHandler.createMenu(1, context.makeMockPlayer(GameType.SURVIVAL).getInventory());
        var ingredients = NonNullList.withSize(10, Ingredient.EMPTY);
        ingredients.set(0, Ingredient.of(Items.STICK));
        ingredients.set(1, Ingredient.of(Items.STICK));
        menu.getSlot(12).set(new ItemStack(Items.STICK));
        var missing = AltarTransferPlan.create(menu, ingredients, false);
        context.assertTrue(missing.clicks().isEmpty() && missing.missing().size() == 1, "One stick cannot fill two slots");

        menu.getSlot(2).set(new ItemStack(Items.DIAMOND));
        menu.getSlot(12).set(new ItemStack(Items.STICK, 3));
        for (int i = 13; i < 48; i++) {
            menu.getSlot(i).set(new ItemStack(Items.STONE, 64));
        }
        var full = AltarTransferPlan.create(menu, ingredients, false);
        context.assertTrue(full.inventoryFull() && full.clicks().isEmpty(), "Do not drop displaced items or partially fill the altar");
        context.succeed();
    }
}
