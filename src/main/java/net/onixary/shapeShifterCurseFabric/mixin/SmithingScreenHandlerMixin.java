package net.onixary.shapeShifterCurseFabric.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.mixin.accessor.ItemCombinerMenuAccessor;
import net.onixary.shapeShifterCurseFabric.mixin.accessor.SmithingMenuAccessor;
import net.onixary.shapeShifterCurseFabric.recipes.ISmithingRecipeEX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmithingMenu.class)
public class SmithingScreenHandlerMixin {
    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    public void onTake(Player player, ItemStack carried, CallbackInfo ci) {
        SmithingMenu realThis = (SmithingMenu) (Object) this;
        ItemCombinerMenuAccessor combiner = (ItemCombinerMenuAccessor) realThis;
        Level level = ((SmithingMenuAccessor) realThis).ssc_getLevel();
        if (level.isClientSide()) {
            return;
        }
        if (!(realThis.getSlot(SmithingMenu.RESULT_SLOT).container instanceof RecipeCraftingHolder holder)) {
            return;
        }
        RecipeHolder<?> recipeHolder = holder.getRecipeUsed();
        if (recipeHolder != null && recipeHolder.value() instanceof ISmithingRecipeEX iSmithingRecipeEX && iSmithingRecipeEX.overrideVanillaOnTakeOutput()) {
            iSmithingRecipeEX.onTakeOutput(realThis, player, carried);
            carried.onCraftedBy(player, carried.getCount());
            combiner.ssc_getAccess().execute((world, pos) -> world.levelEvent(1044, pos, 0));
            ci.cancel();
        }
    }
}
