package io.github.apace100.apoli.power;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleType;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class ScalePowerState {

    private static final Map<LivingEntity, Map<ScaleType, EntityState>> STATES = new WeakHashMap<>();

    private final ScaleType scaleType;
    private final List<AttributeModifier> modifiers = new ArrayList<>();
    private float baseline = Float.NaN;

    ScalePowerState(ScaleType scaleType) {
        this.scaleType = scaleType;
    }

    void addModifier(AttributeModifier modifier) {
        modifiers.add(modifier);
    }

    void apply(LivingEntity entity, Object owner) {
        if (entity.level().isClientSide()) {
            return;
        }
        Map<ScaleType, EntityState> states = STATES.computeIfAbsent(entity, e -> new IdentityHashMap<>());
        EntityState state = states.get(scaleType);
        if (state == null) {
            float base = Float.isFinite(baseline) ? baseline : scaleType.getScaleData(entity).getBaseScale();
            state = new EntityState(base);
            states.put(scaleType, state);
        }
        baseline = state.baseline;
        state.contributions.put(owner, new ArrayList<>(modifiers));
        state.refresh(entity, scaleType);
    }

    void remove(LivingEntity entity, Object owner) {
        if (entity.level().isClientSide()) {
            return;
        }
        Map<ScaleType, EntityState> states = STATES.get(entity);
        if (states == null) {
            if (Float.isFinite(baseline)) {
                setScale(scaleType.getScaleData(entity), baseline);
            }
            return;
        }
        EntityState state = states.get(scaleType);
        if (state == null) {
            if (Float.isFinite(baseline)) {
                setScale(scaleType.getScaleData(entity), baseline);
            }
            return;
        }
        state.contributions.remove(owner);
        if (state.contributions.isEmpty()) {
            setScale(scaleType.getScaleData(entity), state.baseline);
            states.remove(scaleType);
            if (states.isEmpty()) {
                STATES.remove(entity);
            }
        } else {
            state.refresh(entity, scaleType);
        }
    }

    Tag toTag() {
        CompoundTag tag = new CompoundTag();
        if (Float.isFinite(baseline)) {
            tag.putFloat("scale_baseline", baseline);
        }
        return tag;
    }

    void fromTag(Tag tag) {
        if (tag instanceof CompoundTag compound && compound.contains("scale_baseline")) {
            baseline = compound.getFloat("scale_baseline").orElse(Float.NaN);
        }
    }

    private static void setScale(ScaleData data, float scale) {
        if (!Float.isFinite(scale) || scale <= 0.0F) {
            return;
        }
        if (Float.floatToIntBits(data.getBaseScale()) == Float.floatToIntBits(scale)
            && Float.floatToIntBits(data.getTargetScale()) == Float.floatToIntBits(scale)) {
            return;
        }
        data.setScale(scale);
    }

    private static final class EntityState {

        private final float baseline;
        private final Map<Object, List<AttributeModifier>> contributions = new IdentityHashMap<>();

        private EntityState(float baseline) {
            this.baseline = baseline;
        }

        private void refresh(LivingEntity entity, ScaleType scaleType) {
            double addition = 0.0D;
            double multiplyBase = 0.0D;
            double multiplyTotal = 1.0D;
            for (List<AttributeModifier> list : contributions.values()) {
                for (AttributeModifier modifier : list) {
                    switch (modifier.operation()) {
                        case ADD_VALUE -> addition += modifier.amount();
                        case ADD_MULTIPLIED_BASE -> multiplyBase += modifier.amount();
                        case ADD_MULTIPLIED_TOTAL -> multiplyTotal *= 1.0D + modifier.amount();
                    }
                }
            }
            double factor = (1.0D + addition) * (1.0D + multiplyBase) * multiplyTotal;
            if (Double.isFinite(factor) && factor > 0.0D) {
                setScale(scaleType.getScaleData(entity), (float) (baseline * factor));
            }
        }
    }
}
