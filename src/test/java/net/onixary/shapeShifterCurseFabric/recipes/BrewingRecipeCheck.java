package net.onixary.shapeShifterCurseFabric.recipes;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.onixary.shapeShifterCurseFabric.items.RegCustomItem;
import net.onixary.shapeShifterCurseFabric.items.RegCustomPotions;

public class BrewingRecipeCheck {
    @GameTest
    public void customIngredientsRemainBrewableAfterReload(GameTestHelper c) {
        var ingredient = new ItemStack(RegCustomItem.MOONDUST_MATRIX);
        c.assertTrue(BrewingRecipeUtils.isIngredient(ingredient), "Static brewing ingredient must survive data reload");
        var input = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        var output = BrewingRecipeUtils.findResult(input, ingredient);
        var expectedPotion = BuiltInRegistries.POTION.wrapAsHolder(RegCustomPotions.MOONDUST_POTION);
        c.assertTrue(output != null && output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).potion().orElse(null) == expectedPotion,
                "Awkward potion plus moondust matrix must brew moondust potion");
        var pos = c.absolutePos(new BlockPos(1, 1, 1));
        c.getLevel().setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
        var stand = (BrewingStandBlockEntity) c.getLevel().getBlockEntity(pos);
        c.assertTrue(stand != null && stand.canPlaceItem(3, ingredient), "Brewing stand ingredient slot must accept custom ingredients");
        var player = c.makeMockPlayer(GameType.SURVIVAL);
        var menu = new BrewingStandMenu(0, player.getInventory());
        c.assertTrue(menu.getSlot(3).mayPlace(ingredient), "Brewing menu ingredient slot must accept custom ingredients");
        player.discard();
        c.succeed();
    }
}
