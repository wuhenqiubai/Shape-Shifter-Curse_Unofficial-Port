package net.onixary.shapeShifterCurseFabric.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.util.AppleSkinFoodCompat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public final class AppleSkinNeoForgeCompat {
    private static final String EVENT_CLASS = "squeek.appleskin.api.event.FoodValuesEvent";
    private static boolean registered;
    private static boolean reportedFailure;

    private AppleSkinNeoForgeCompat() {}

    public static void register() {
        if (registered) {
            return;
        }
        try {
            Class<?> eventClass = Class.forName(EVENT_CLASS);
            Field modifiedField = findField(eventClass, "modifiedFoodProperties", "modifiedFoodComponent");
            Field defaultField = findField(eventClass, "defaultFoodProperties", "defaultFoodComponent");
            Field playerField = eventClass.getField("player");
            Field itemStackField = eventClass.getField("itemStack");
            Class<?> busClass = Class.forName("net.neoforged.neoforge.common.NeoForge");
            Object eventBus = busClass.getField("EVENT_BUS").get(null);
            Class<?> priorityClass = Class.forName("net.neoforged.bus.api.EventPriority");
            Object priority = Enum.valueOf(priorityClass.asSubclass(Enum.class), "NORMAL");
            Method addListener = eventBus.getClass().getMethod("addListener", priorityClass, Class.class, Consumer.class);
            Consumer<Object> handler = event -> {
                try {
                    Player player = (Player) playerField.get(event);
                    ItemStack itemStack = (ItemStack) itemStackField.get(event);
                    FoodProperties base = (FoodProperties) defaultField.get(event);
                    FoodProperties modified = AppleSkinFoodCompat.getModifiedFood(player, itemStack, base);
                    if (modified != null) {
                        modifiedField.set(event, modified);
                    }
                } catch (Throwable ignored) {
                }
            };
            addListener.invoke(eventBus, priority, eventClass, handler);
            registered = true;
        } catch (Throwable t) {
            reportFailure(t);
        }
    }

    private static Field findField(Class<?> owner, String... names) throws NoSuchFieldException {
        for (String name : names) {
            try {
                return owner.getField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(String.join("/", names));
    }

    private static void reportFailure(Throwable t) {
        if (!reportedFailure) {
            reportedFailure = true;
            ShapeShifterCurseFabric.LOGGER.warn("AppleSkin NeoForge compat: failed to register food values listener: {}", t.toString());
        }
    }
}
