package net.onixary.shapeShifterCurseFabric.util;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.ModifyFoodPower;
import io.github.apace100.apoli.util.modifier.Modifier;
import io.github.apace100.apoli.util.modifier.ModifierUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class AppleSkinFoodCompat {
    private AppleSkinFoodCompat() {}

    public static boolean hasCustomFood(Player player, ItemStack itemStack) {
        return player != null && itemStack != null && CustomEdibleUtils.getPowerFoodComponent(player, itemStack) != null;
    }

    public static FoodProperties getModifiedFood(Player player, ItemStack itemStack, FoodProperties base) {
        if (player == null || itemStack == null) {
            return null;
        }
        FoodProperties powerFood = CustomEdibleUtils.getPowerFoodComponent(player, itemStack);
        FoodProperties itemFood = powerFood != null ? powerFood : base;
        if (itemFood == null) {
            return null;
        }
        List<ModifyFoodPower> applicable = PowerHolderComponent.getPowers(player, ModifyFoodPower.class)
                .stream()
                .filter(power -> power.doesApply(itemStack))
                .toList();
        List<Modifier> foodModifiers = applicable.stream()
                .flatMap(power -> power.getFoodModifiers().stream())
                .toList();
        int hunger = foodModifiers.isEmpty()
                ? itemFood.nutrition()
                : (int) ModifierUtil.applyModifiers(player, foodModifiers, itemFood.nutrition());
        List<Modifier> saturationModifiers = applicable.stream()
                .flatMap(power -> power.getSaturationModifiers().stream())
                .toList();
        float saturation = saturationModifiers.isEmpty()
                ? itemFood.saturation()
                : (float) ModifierUtil.applyModifiers(player, saturationModifiers, itemFood.saturation());
        boolean alwaysEdible = itemFood.canAlwaysEat() || applicable.stream().anyMatch(ModifyFoodPower::doesMakeAlwaysEdible);
        if (powerFood != null
                || hunger != itemFood.nutrition()
                || saturation != itemFood.saturation()
                || alwaysEdible != itemFood.canAlwaysEat()) {
            return new FoodProperties(hunger, saturation, alwaysEdible, itemFood.eatSeconds(), itemFood.usingConvertsTo(), itemFood.effects());
        }
        return null;
    }
}
