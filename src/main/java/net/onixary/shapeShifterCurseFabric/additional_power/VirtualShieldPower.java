package net.onixary.shapeShifterCurseFabric.additional_power;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.data.ApoliDataTypes;
import io.github.apace100.apoli.power.Power;
import io.github.apace100.apoli.power.PowerType;
import io.github.apace100.apoli.power.factory.PowerFactory;
import io.github.apace100.apoli.power.factory.action.ActionFactory;
import io.github.apace100.apoli.power.factory.condition.ConditionFactory;
import io.github.apace100.calio.data.SerializableData;
import io.github.apace100.calio.data.SerializableDataTypes;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class VirtualShieldPower extends Power {
    private final ConditionFactory<Entity>.Instance activeShieldCondition;
    private final boolean lockInteractions;
    private final int thornsLevel;
    private final ConditionFactory<Entity>.Instance thornsCondition;
    private final ActionFactory<Entity>.Instance takenDamageAction;
    private final ActionFactory<Entity>.Instance normalDamageAction;
    private final ActionFactory<Entity>.Instance shieldBreakAction;
    private final int cooldown;

    private static final int MAX_TRACKED_ATTACKERS = 64;
    private static final UUID FALLBACK_ATTACKER = new UUID(0L, 0L);

    private final Map<UUID, Long> cooldownTracker = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Long> eldest) {
            return size() > MAX_TRACKED_ATTACKERS;
        }
    };

    private boolean canTrigger(Entity attacker) {
        if (this.cooldown <= 0) {
            return true;
        }
        UUID key = attacker != null ? attacker.getUUID() : FALLBACK_ATTACKER;
        long now = this.entity.level().getGameTime();
        Long last = this.cooldownTracker.get(key);
        if (last != null && now - last < this.cooldown) {
            return false;
        }
        this.cooldownTracker.put(key, now);
        return true;
    }

    @Override
    public void onRemoved() {
        this.cooldownTracker.clear();
    }

    public VirtualShieldPower(PowerType<?> type, LivingEntity entity, SerializableData.Instance data) {
        super(type, entity);
        this.activeShieldCondition = data.get("active_shield_condition");
        this.lockInteractions = data.getBoolean("lock_interactions");
        this.thornsLevel = data.getInt("thorns_level");
        this.thornsCondition = data.get("thorns_condition");
        this.takenDamageAction = data.get("taken_damage_action");
        this.normalDamageAction = data.get("normal_damage_action");
        this.shieldBreakAction = data.get("shield_break_action");
        this.cooldown = data.getInt("action_cooldown_entity");
    }

    private boolean isRaised() {
        return activeShieldCondition == null || activeShieldCondition.test(entity);
    }

    public static boolean blocksInteractions(Player player) {
        return PowerHolderComponent.hasPower(player, VirtualShieldPower.class,
                shield -> shield.lockInteractions && shield.isRaised());
    }

    private static InteractionResult checkInteraction(Player player) {
        return blocksInteractions(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    static void registerInteractionChecks() {
        AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> checkInteraction(player));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> checkInteraction(player));
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> !blocksInteractions(player));
        UseEntityCallback.EVENT.register((player, world, hand, target, hit) -> checkInteraction(player));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> checkInteraction(player));
        UseItemCallback.EVENT.register((player, world, hand) ->
                new InteractionResultHolder<>(checkInteraction(player), player.getItemInHand(hand)));
    }

    public boolean blockDamage(DamageSource source) {
        Vec3 vec3d;
        AbstractArrow persistentProjectileEntity;
        Entity attacker = source.getDirectEntity();
        boolean bl = attacker instanceof AbstractArrow && (persistentProjectileEntity = (AbstractArrow) attacker).getPierceLevel() > 0;
	    if (!source.is(DamageTypeTags.BYPASSES_SHIELD) && isRaised() && !bl && (vec3d = source.getSourcePosition()) != null) {
            Vec3 vec3d2 = this.entity.getViewVector(1.0f);
            Vec3 vec3d3 = vec3d.vectorTo(this.entity.position()).normalize();
            vec3d3 = new Vec3(vec3d3.x, 0.0, vec3d3.z);
        if (vec3d3.dot(vec3d2) < 0.0) {
            Entity cooldownKey = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
            if (canTrigger(cooldownKey)) {
                if (this.takenDamageAction != null) {
                    this.takenDamageAction.accept(this.entity);
                }
                if (attacker instanceof LivingEntity livingEntity && livingEntity.canDisableShield()) {
                    if (this.shieldBreakAction != null) {
                        this.shieldBreakAction.accept(this.entity);
                    }
                } else {
                    if (this.normalDamageAction != null) {
                        this.normalDamageAction.accept(this.entity);
                    }
                }
            }
            return true;
        }
    }
        return false;
    }

    public int getThornsLevel() {
        return thornsLevel > 0 && (thornsCondition == null || thornsCondition.test(entity)) ? thornsLevel : 0;
    }

    public static void applyThorns(LivingEntity defender, DamageSource source, int level) {
        if (level <= 0 || defender.level().isClientSide || source.is(DamageTypes.THORNS)) return;
        // 远程攻击反伤射手而非弹射物。只复用荆棘判定，不消耗玩家身上其他附魔装备的耐久。
        Entity attacker = source.getEntity();
        if (attacker == null || attacker == defender) return;
        var random = defender.getRandom();
        if (random.nextFloat() < 0.15F * level) {
            int damage = level > 10 ? level - 10 : 1 + random.nextInt(4);
            attacker.hurt(defender.damageSources().thorns(defender), damage);
        }
    }

    public static PowerFactory<?> createFactory() {
        return new PowerFactory<>(
                ShapeShifterCurseFabric.identifier("virtual_shield"),
                new SerializableData()
                        .add("active_shield_condition", ApoliDataTypes.ENTITY_CONDITION, null)
                        .add("lock_interactions", SerializableDataTypes.BOOLEAN, false)
                        .add("thorns_level", SerializableDataTypes.INT, 0)
                        .add("thorns_condition", ApoliDataTypes.ENTITY_CONDITION, null)
                        .add("action_cooldown_entity", SerializableDataTypes.INT, 0)
                        .add("taken_damage_action", ApoliDataTypes.ENTITY_ACTION, null)
                        .add("normal_damage_action", ApoliDataTypes.ENTITY_ACTION, null)
                        .add("shield_break_action", ApoliDataTypes.ENTITY_ACTION, null),
                data -> (powerType, entity) -> new VirtualShieldPower(powerType, entity, data)
        );
    }
}
