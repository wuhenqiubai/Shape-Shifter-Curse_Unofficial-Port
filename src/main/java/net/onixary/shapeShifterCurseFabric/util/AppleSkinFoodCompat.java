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

    public static FoodProperties getCustomFood(Player player, ItemStack itemStack) {
        if (player == null || itemStack == null) {
            return null;
        }
        return CustomEdibleUtils.getPowerFoodComponent(player, itemStack);
    }

    public static FoodProperties getModifiedFood(Player player, ItemStack itemStack, FoodProperties base) {
        if (player == null || itemStack == null) {
            return null;
        }
        FoodProperties powerFood = getCustomFood(player, itemStack);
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
        List<Modifier> saturationModifiers = applicable.stream()
                .flatMap(power -> power.getSaturationModifiers().stream())
                .toList();
        boolean alwaysEdible = itemFood.canAlwaysEat() || applicable.stream().anyMatch(ModifyFoodPower::doesMakeAlwaysEdible);
        if (powerFood == null && foodModifiers.isEmpty() && saturationModifiers.isEmpty() && alwaysEdible == itemFood.canAlwaysEat()) {
            return null;
        }
        int baseNutrition = itemFood.nutrition();
        int hunger = baseNutrition;
        float saturation = itemFood.saturation();
        if (!foodModifiers.isEmpty() || !saturationModifiers.isEmpty()) {
            hunger = foodModifiers.isEmpty()
                    ? baseNutrition
                    : (int) ModifierUtil.applyModifiers(player, foodModifiers, baseNutrition);
            float origSatMod = baseNutrition != 0 ? itemFood.saturation() / (baseNutrition * 2.0F) : 0.0F;
            float satMod = saturationModifiers.isEmpty()
                    ? origSatMod
                    : (float) ModifierUtil.applyModifiers(player, saturationModifiers, origSatMod);
            saturation = hunger * 2.0F * satMod;
        }
        return new FoodProperties(hunger, saturation, alwaysEdible, itemFood.eatSeconds(), itemFood.usingConvertsTo(), itemFood.effects());
    }
}
