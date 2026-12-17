package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.Power;
import io.github.apace100.apoli.power.PowerType;
import io.github.apace100.apoli.power.factory.PowerFactory;
import io.github.apace100.calio.data.SerializableData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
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

    public static PowerFactory<?> createFactory() {
        return new PowerFactory<>(
                ShapeShifterCurseFabric.identifier("no_saddle_riding"),
                new SerializableData(),
                data -> NoSaddleRidingPower::new
        ).allowCondition();
    }
}
