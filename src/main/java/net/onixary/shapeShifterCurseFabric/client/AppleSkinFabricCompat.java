package net.onixary.shapeShifterCurseFabric.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.food.FoodProperties;
import net.onixary.shapeShifterCurseFabric.util.AppleSkinFoodCompat;
import squeek.appleskin.api.event.FoodValuesEvent;

@Environment(EnvType.CLIENT)
public final class AppleSkinFabricCompat {
    private AppleSkinFabricCompat() {}

    public static void register() {
        FoodValuesEvent.EVENT.register(event -> {
            FoodProperties modified = AppleSkinFoodCompat.getModifiedFood(event.player, event.itemStack, event.defaultFoodComponent);
            if (modified != null) {
                event.modifiedFoodComponent = modified;
            }
        });
    }
}
