package net.onixary.shapeShifterCurseFabric.mixin.integration;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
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
// 排除逻辑在net.onixary.shapeShifterCurseFabric.mixin.plugin.MixinConfigPlugin里临时注册
public class AppleSkin {
    static {
        // 写一个理应不会抛异常的静态代码块，防止之后修改MixinConfigPlugin出错导致出现其他问题
        if (!FabricLoader.getInstance().isModLoaded("appleskin")) {
            throw new IllegalStateException("AppleSkin mixin was loaded but appleskin is not installed!");
        }
    }

    @Inject(method = "canConsume", at = @At("HEAD"), cancellable = true)
    private static void shapeShifterCurseFabric$canConsume(Player player, FoodProperties foodComponent, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && foodComponent != null) {
            boolean CanConsume = player.canEat(foodComponent.canAlwaysEat());
            if (CanConsume) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "isFood", at = @At("HEAD"), cancellable = true)
    private static void shapeShifterCurseFabric$isFood(ItemStack itemStack, CallbackInfoReturnable<Boolean> cir) {
        if (AppleSkinFoodCompat.hasCustomFood(Minecraft.getInstance().player, itemStack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getDefaultFoodValues", at = @At("HEAD"), cancellable = true)
    private static void shapeShifterCurseFabric$getDefaultFoodValues(ItemStack itemStack, CallbackInfoReturnable<FoodProperties> cir) {
        if (itemStack == null) return;

        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        FoodProperties result = AppleSkinFoodCompat.getModifiedFood(player, itemStack, itemStack.get(DataComponents.FOOD));
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
