package net.onixary.shapeShifterCurseFabric.mixin.integration;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.onixary.shapeShifterCurseFabric.util.AppleSkinFoodCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import squeek.appleskin.helpers.ConsumableFood;
import squeek.appleskin.helpers.FoodHelper;

@Mixin(FoodHelper.class)
public class AppleSkinNeoForge {
    @Inject(method = "isFood", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ssc$isFood(ItemStack itemStack, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (AppleSkinFoodCompat.hasCustomFood(player, itemStack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getDefaultFoodValues", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ssc$getDefaultFoodValues(ItemStack itemStack, Player player, CallbackInfoReturnable<ConsumableFood> cir) {
        FoodProperties customFood = AppleSkinFoodCompat.getCustomFood(player, itemStack);
        if (customFood != null) {
            Consumable consumable = itemStack.getOrDefault(DataComponents.CONSUMABLE, ssc$defaultConsumable());
            cir.setReturnValue(new ConsumableFood(customFood, consumable));
        }
    }

    private static Consumable ssc$defaultConsumable() {
        try {
            return (Consumable) FoodHelper.class.getField("DEFAULT_CONSUMABLE_COMPONENT").get(null);
        } catch (Throwable ignored) {
        }
        try {
            return (Consumable) FoodHelper.class.getField("DEFAULT_CONSUMABLE").get(null);
        } catch (Throwable ignored) {
        }
        return null;
    }
}
