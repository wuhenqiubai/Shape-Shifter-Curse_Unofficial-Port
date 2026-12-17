package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.Power;
import io.github.apace100.apoli.power.PowerType;
import io.github.apace100.apoli.power.factory.PowerFactory;
import io.github.apace100.calio.data.SerializableData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;

public class NoSaddleRidingPower extends Power {
    public NoSaddleRidingPower(PowerType<?> type, LivingEntity entity) {
        super(type, entity);
    }

    public static boolean preventsRiding(Player player, Entity vehicle) {
        // 按坐骑种类判定，未驯服的马也受限。羊驼继承了 Saddleable，但不能装鞍。
        return vehicle instanceof LivingEntity && vehicle instanceof Saddleable && !(vehicle instanceof Llama)
                && PowerHolderComponent.hasPower(player, NoSaddleRidingPower.class);
    }

    // 在交互改变手中物品或拴绳状态前判断，避免把喂食、装备和打开背包也当成骑乘。
    public static boolean shouldSuppressMountSwing(Player player, Entity target, InteractionHand hand) {
        if (!(target instanceof Animal animal) || !preventsRiding(player, target)
                || animal.isBaby() || animal.getLeashHolder() == player) {
            return false;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (animal.isFood(stack) || stack.is(Items.LEAD) && animal.canHaveALeashAttachedToIt()
                || stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME) || stack.getItem() instanceof SpawnEggItem) {
            return false;
        }
        if (animal instanceof AbstractHorse horse) {
            if (horse.isTamed() && player.isSecondaryUseActive()) return false;
            if (!horse.isTamed() && !stack.isEmpty()) return false;
            if (stack.is(Items.SADDLE) && !horse.isSaddled() && horse.isSaddleable()) return false;
            if (horse.canUseSlot(EquipmentSlot.BODY) && horse.isBodyArmorItem(stack) && !horse.isWearingBodyArmor())
                return false;
            if (horse instanceof AbstractChestedHorse donkey && !donkey.hasChest() && stack.is(Items.CHEST))
                return false;
            return horse instanceof Camel ? horse.getPassengers().size() < 2 : !horse.isVehicle();
        }
        // 猪和炽足兽只有装鞍后才会尝试上骑。
        return ((Saddleable) animal).isSaddled() && !animal.isVehicle() && !player.isSecondaryUseActive();
    }

    public static PowerFactory<?> createFactory() {
        return new PowerFactory<>(
                ShapeShifterCurseFabric.identifier("no_saddle_riding"),
                new SerializableData(),
                data -> NoSaddleRidingPower::new
        ).allowCondition();
    }
}
