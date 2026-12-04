package net.onixary.shapeShifterCurseFabric.mixin.mob;

import io.github.apace100.apoli.component.PowerHolderComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.additional_power.HostileWolfPower;
import org.jspecify.annotations.NonNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(Wolf.class)
public abstract class WolfEntityMixin extends TamableAnimal implements NeutralMob {
    protected WolfEntityMixin(EntityType<? extends TamableAnimal> entityType, Level world) {
        super(entityType, world);
    }

    public boolean canAttack(@NonNull LivingEntity entity) {
        List<HostileWolfPower> hostileWolfPower = PowerHolderComponent.getPowers(entity, HostileWolfPower.class);
        if (!hostileWolfPower.isEmpty()) {
            double maxRange = hostileWolfPower.stream().mapToDouble(p -> p.range).max().getAsDouble();
            return this.distanceToSqr(entity) <= maxRange * maxRange;
        }
        return false;
    }

    @Unique
    private boolean canAttackTarget(@NonNull LivingEntity entity, @NonNull ServerLevel level) {
        return canAttack(entity);
    }

    @Inject(method = "registerGoals", at = @At("RETURN"))
    private void registerGoals(CallbackInfo ci) {
        Wolf realThis = (Wolf) (Object) this;
        this.targetSelector.addGoal(5, new NonTameRandomTargetGoal<Player>(realThis, Player.class, false, this::canAttackTarget));
    }
}
