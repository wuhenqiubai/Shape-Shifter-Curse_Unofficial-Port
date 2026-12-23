package net.onixary.shapeShifterCurseFabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.apace100.apoli.component.PowerHolderComponent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import io.github.apace100.apoli.power.CooldownPower;
import net.onixary.shapeShifterCurseFabric.additional_power.AdditionalPowers;
import net.onixary.shapeShifterCurseFabric.additional_power.AlwaysSweepingPower;
import net.onixary.shapeShifterCurseFabric.additional_power.CriticalDamageModifierPower;
import net.onixary.shapeShifterCurseFabric.additional_power.EnhancedFallingAttackPower;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import net.onixary.shapeShifterCurseFabric.additional_power.ActionOnCombatHitPower;

@Mixin(Player.class)
public abstract class PlayerEntityAttackMixin {

    // 鹿角格挡保留原版击退和格挡声，但不能触发普通盾牌的冷却及破盾声。
    @ModifyExpressionValue(method = "blockUsingItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getSecondsToDisableBlocking()F"))
    private float ssc$canDisableShield(float seconds) {
        if (seconds <= 0.0f) return seconds;
        Player player = (Player) (Object) this;
        if (player.isBlocking() || !(AdditionalPowers.ANTLER_BLOCK_HELD.get(player) instanceof CooldownPower held)
                || held.getRemainingTicks() <= 0) {
            return seconds;
        }
        return 0.0f;
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean ssc$successfulPrimaryHit(Entity instance, DamageSource damageSource, float f, Operation<Boolean> original, @Local(ordinal = 2) boolean critical) {
        float before = ActionOnCombatHitPower.health(instance);
        boolean success = original.call(instance, damageSource, f + ActionOnCombatHitPower.meleeBonus((Player) (Object) this, instance));
        if (success) {
            float dealt = before - ActionOnCombatHitPower.health(instance);
            Player player = (Player) (Object) this;
            ActionOnCombatHitPower.fire(player, instance, "melee", dealt);
            if (critical) ActionOnCombatHitPower.fire(player, instance, "critical", dealt);
            else ActionOnCombatHitPower.fire(player, instance, "non_critical_melee", dealt);
        }
        return success;
    }

    /**
     * This mixin is used to force the sweeping attack effect when the AlwaysSweepingPower is active.
     * Used in ocelot_3 form.
     */
    @ModifyVariable(
            method = {"attack"},
            at = @At("STORE"),
            ordinal = 3
    )
    private boolean forceSweeping(boolean value) {

        PowerHolderComponent component = PowerHolderComponent.KEY.get(this);

        for (AlwaysSweepingPower power : component.getPowers(AlwaysSweepingPower.class)) {
            if (power.isActive()) {
                return true;
            }
        }
        return value;
    }

    @ModifyVariable(method = "attack(Lnet/minecraft/world/entity/Entity;)V", ordinal = 0, at = @At(value = "STORE", ordinal = 3))
    private float modifyCriticalDamage(float criticalDamage, @Local(ordinal = 0, argsOnly = true) Entity target) {
        Player player = (Player) (Object) this;
        List<CriticalDamageModifierPower> critModifierPowers = PowerHolderComponent.getPowers(player, CriticalDamageModifierPower.class);
        List<EnhancedFallingAttackPower> fallingAttackPowers = PowerHolderComponent.getPowers(player, EnhancedFallingAttackPower.class);
        if (critModifierPowers.isEmpty() && fallingAttackPowers.isEmpty()) return criticalDamage;

        float damage = criticalDamage / CriticalDamageModifierPower.VANILLA_CRIT_MULTIPLIER;
        for (CriticalDamageModifierPower power : critModifierPowers) {
            damage *= power.getMultiplier();
            power.executeAction();
        }
        if (!fallingAttackPowers.isEmpty()) {
            float fallMultiplier = 1.0f;
            for (EnhancedFallingAttackPower power : fallingAttackPowers) {
                fallMultiplier = Math.max(fallMultiplier, power.getFallMultiplier((float) player.fallDistance));
            }
            damage *= fallMultiplier;
            for (EnhancedFallingAttackPower power : fallingAttackPowers) {
                power.executeTargetAction(target);
                power.executeSelfAction();
            }
        }
        return damage;
    }
}