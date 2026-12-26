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

public class LavaVisionPower extends AttributePower {

    private final float s;
    private final float v;
    private final ScalePowerState scaleState = new ScalePowerState(ScaleTypes.LAVA_VISIBILITY);

    public LavaVisionPower(PowerType<?> type, LivingEntity entity, float s, float v) {
        super(type, entity, false);
        this.s = s;
        this.v = v;
        scaleState.addModifier(new AttributeModifier(Apoli.identifier("lava_vision"), v - 1.0F, AttributeModifier.Operation.ADD_VALUE));
        this.setTicking(true);
    }

    public float getS() {
        return s;
    }

    public float getV() {
        return v;
    }

    @Override
    public void onAdded() {
        super.onAdded();
        if (this.isActive()) {
            scaleState.apply(entity, this);
        }
    }

    @Override
    public void tick() {
        if (entity.tickCount % 10 == 0) {
            if (this.isActive()) {
                scaleState.apply(entity, this);
            } else {
                scaleState.remove(entity, this);
            }
        }
    }

    @Override
    public void onRemoved() {
        super.onRemoved();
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
        return new PowerFactory<>(Apoli.identifier("lava_vision"),
            new SerializableData()
                .add("s", SerializableDataTypes.FLOAT)
                .add("v", SerializableDataTypes.FLOAT),
            data ->
                (type, player) ->
                    new LavaVisionPower(type, player, data.getFloat("s"), data.getFloat("v")))
            .allowCondition();
    }
}
