package net.onixary.shapeShifterCurseFabric.mixin.mob;

import io.github.apace100.apoli.component.PowerHolderComponent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.onixary.shapeShifterCurseFabric.additional_power.HostileWolfPower;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(Wolf.class)
public abstract class WolfEntityMixin extends TamableAnimal implements NeutralMob {
    protected WolfEntityMixin(EntityType<? extends TamableAnimal> entityType, Level world) {
        super(entityType, world);
    }

    public boolean canAttack(LivingEntity entity) {
        List<HostileWolfPower> hostileWolfPower = PowerHolderComponent.getPowers(entity, HostileWolfPower.class);
        if (!hostileWolfPower.isEmpty()) {
            double maxRange = hostileWolfPower.stream().mapToDouble(p -> p.range).max().getAsDouble();
            return this.distanceToSqr(entity) <= maxRange * maxRange;
        }
        return false;
    }

    @Inject(method = "registerGoals", at = @At("RETURN"))
    private void registerGoals(CallbackInfo ci) {
        Wolf realThis = (Wolf) (Object) this;
        this.targetSelector.addGoal(5, new NonTameRandomTargetGoal<>(realThis, Player.class, false, this::canAttack));
    }
}
