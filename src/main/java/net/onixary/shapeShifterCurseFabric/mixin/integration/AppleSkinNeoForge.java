package net.onixary.shapeShifterCurseFabric.mixin.integration;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.onixary.shapeShifterCurseFabric.util.AppleSkinFoodCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import squeek.appleskin.helpers.FoodHelper;

@Mixin(FoodHelper.class)
public class AppleSkinNeoForge {
    @Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
    private static void ssc$isFood(ItemStack itemStack, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (AppleSkinFoodCompat.hasCustomFood(player, itemStack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getDefaultFoodValues", at = @At("RETURN"), cancellable = true)
    private static void ssc$getDefaultFoodValues(ItemStack itemStack, Player player, CallbackInfoReturnable<FoodProperties> cir) {
        FoodProperties result = AppleSkinFoodCompat.getModifiedFood(player, itemStack, cir.getReturnValue());
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
