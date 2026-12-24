package net.onixary.shapeShifterCurseFabric.mixin;

import net.minecraft.world.item.ItemStack;
import net.onixary.shapeShifterCurseFabric.recipes.BrewingRecipeUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$IngredientsSlot")
public class BrewingStandMenuIngredientsSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void ssc$mayPlace(ItemStack itemStack, CallbackInfoReturnable<Boolean> cir) {
        if (BrewingRecipeUtils.isIngredient(itemStack)) {
            cir.setReturnValue(true);
        }
    }
}
