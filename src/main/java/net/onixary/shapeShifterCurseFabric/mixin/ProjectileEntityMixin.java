package net.onixary.shapeShifterCurseFabric.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.util.modifier.Modifier;
import io.github.apace100.apoli.util.modifier.ModifierUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.onixary.shapeShifterCurseFabric.additional_power.ProjectileDivergenceModifyPower;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

@Mixin(Projectile.class)
public abstract class ProjectileEntityMixin {
    @Shadow
    public abstract @Nullable Entity getOwner();


    // @ModifyVariable(method = "setVelocity(Lnet/minecraft/entity/Entity;FFFFF)V", at = @At("HEAD"), ordinal = 4, argsOnly = true)
    // private float setVelocityA(float divergence, @Local(argsOnly = true) Entity owner) {
    //     List<ProjectileDivergenceModifyPower> powers = PowerHolderComponent.getPowers(owner, ProjectileDivergenceModifyPower.class);
    //     List<Modifier> modifiers = powers.stream()
    //             .flatMap(p -> p.getModifiers().stream())
    //             .toList();
    //     return (float) ModifierUtil.applyModifiers(owner, modifiers, divergence);
    // }

    @ModifyArg(method = "shootFromRotation",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/Projectile;shoot(DDDFF)V"),
            index = 4)
    private float setVelocityB(float divergence, @Local(argsOnly = true) Entity shooter) {
        Entity owner = shooter != null ? shooter : this.getOwner();
        if (owner == null) return divergence;
        List<ProjectileDivergenceModifyPower> powers = PowerHolderComponent.getPowers(owner, ProjectileDivergenceModifyPower.class);
        List<Modifier> modifiers = powers.stream()
                .flatMap(p -> p.getModifiers().stream())
                .toList();
        return (float) ModifierUtil.applyModifiers(owner, modifiers, divergence);
    }
}
