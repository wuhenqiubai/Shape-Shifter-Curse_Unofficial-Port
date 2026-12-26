package io.github.apace100.apoli.power;

import io.github.apace100.apoli.Apoli;
import io.github.apace100.apoli.power.factory.PowerFactory;
import io.github.apace100.calio.data.SerializableData;
import io.github.apace100.calio.data.SerializableDataTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import virtuoel.pehkui.api.ScaleTypes;

import java.util.List;

public class ModifyLavaSpeedPower extends ConditionedAttributePower {

    private final ScalePowerState scaleState = new ScalePowerState(ScaleTypes.LAVA_SWIMMING_SPEED);
    private final int tickRate;

    public ModifyLavaSpeedPower(PowerType<?> type, LivingEntity entity) {
        this(type, entity, 10);
    }

    private ModifyLavaSpeedPower(PowerType<?> type, LivingEntity entity, int tickRate) {
        super(type, entity, tickRate, false);
        this.tickRate = tickRate;
    }

    private void addScaleModifier(AttributeModifier modifier) {
        scaleState.addModifier(modifier);
    }

    @Override
    public void onAdded() {
        if (this.isActive()) {
            scaleState.apply(entity, this);
        }
    }

    @Override
    public void tick() {
        if (entity.tickCount % tickRate == 0) {
            if (this.isActive()) {
                scaleState.apply(entity, this);
            } else {
                scaleState.remove(entity, this);
            }
        }
    }

    @Override
    public void onRemoved() {
        scaleState.remove(entity, this);
    }

    @Override
    public void onLost() {
        scaleState.remove(entity, this);
    }

    @Override
    public Tag toTag(HolderLookup.Provider provider) {
        return scaleState.toTag();
    }

    @Override
    public void fromTag(Tag tag, HolderLookup.Provider provider) {
        scaleState.fromTag(tag);
    }

    public static PowerFactory createFactory() {
        return new PowerFactory<>(Apoli.identifier("modify_lava_speed"),
            new SerializableData()
                .add("modifier", SerializableDataTypes.ATTRIBUTE_MODIFIER, null)
                .add("modifiers", SerializableDataTypes.ATTRIBUTE_MODIFIERS, null)
                .add("tick_rate", SerializableDataTypes.INT, 10),
            data ->
                (type, player) -> {
                    ModifyLavaSpeedPower power = new ModifyLavaSpeedPower(type, player, data.getInt("tick_rate"));
                    data.<AttributeModifier>ifPresent("modifier", power::addScaleModifier);
                    data.<List<AttributeModifier>>ifPresent("modifiers",
                        mods -> mods.forEach(power::addScaleModifier)
                    );
                    return power;
                })
            .allowCondition();
    }
}
