package net.onixary.shapeShifterCurseFabric.mixin.mob;

import io.github.apace100.apoli.component.PowerHolderComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.additional_power.HostilePolarBearPower;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(PolarBear.class)
public abstract class PolarBearEntityMixin extends Animal implements NeutralMob {
    protected PolarBearEntityMixin(EntityType<? extends Animal> entityType, Level world) {
        super(entityType, world);
    }

    @Unique
    public boolean canAttack(@NonNull LivingEntity entity) {
        return canAttackTarget(entity, (ServerLevel) this.level());
    }

    @Unique
    private boolean canAttackTarget(@NonNull LivingEntity entity, @NonNull ServerLevel level) {
        List<HostilePolarBearPower> hostilePolarBearPower = PowerHolderComponent.getPowers(entity, HostilePolarBearPower.class);
        if (!hostilePolarBearPower.isEmpty()) {
            double maxRange = hostilePolarBearPower.stream().mapToDouble(p -> p.range).max().getAsDouble();
            return this.distanceToSqr(entity) <= maxRange * maxRange;
        }
        return false;
    }

    @Inject(method = "registerGoals", at = @At("RETURN"))
    private void registerGoals(CallbackInfo ci) {
        PolarBear realThis = (PolarBear) (Object) this;
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<Player>(realThis, Player.class, false, this::canAttackTarget));
    }
}
