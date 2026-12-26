package net.onixary.shapeShifterCurseFabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.apace100.apoli.component.PowerHolderComponent;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.additional_power.ActionOnJumpPower;
import net.onixary.shapeShifterCurseFabric.additional_power.JumpEventCondition;
import net.onixary.shapeShifterCurseFabric.additional_power.SneakingJumpClashPower;
import net.onixary.shapeShifterCurseFabric.additional_power.TripleJumpPower;
import net.onixary.shapeShifterCurseFabric.networking.BytePayload;
import net.onixary.shapeShifterCurseFabric.networking.ModPackets;
import net.onixary.shapeShifterCurseFabric.util.Interface.IJumpController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpMixin implements IJumpController {

    // 注入到 jump() 方法的开头，用于更新 Power 的状态
    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void onJump(CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        // 在计算跳跃速度之前，先让 Power 更新它的内部状态（如跳跃次数）
        PowerHolderComponent.getPowers(entity, TripleJumpPower.class).forEach(TripleJumpPower::onJump);
        if (entity instanceof Player player) {
            JumpEventCondition.setJumping(player, true);
            if (player.level().isClientSide()) {
                FriendlyByteBuf buf = FriendlyByteBufs.create();
                buf.writeUUID(player.getUUID());
                ClientPlayNetworking.send(new BytePayload(BytePayload.id(ModPackets.JUMP_EVENT_ID), buf));
            } else {
                PowerHolderComponent.getPowers(player, ActionOnJumpPower.class).forEach(ActionOnJumpPower::executeAction);
                PowerHolderComponent.getPowers(player, SneakingJumpClashPower.class).forEach(sneakingJumpClashPower -> sneakingJumpClashPower.jumpTicks = 5);
            }
        }
    }

    @WrapOperation(method = "jumpFromGround", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
    private double ssc$restoreJumpVelocity(double jumpPower, double currentY, Operation<Double> original) {
        return jumpPower;
    }

    @ModifyReturnValue(method = "getJumpPower()F", at = @At("RETURN"))
    private float modifyJumpVelocity(float originalVelocity) {
        LivingEntity entity = (LivingEntity) (Object) this;

        return PowerHolderComponent.getPowers(entity, TripleJumpPower.class).stream()
                .findFirst()
                .map(power -> {
                    float powerMultiplier = power.getActiveJumpMultiplier();

                    if (powerMultiplier != 1.0f) {
                        // 假设基础跳跃速度为 0.42F
                        float baseJumpVelocity = 0.42F;
                        // 计算额外效果（如跳跃提升）
                        float additionalVelocity = originalVelocity - baseJumpVelocity;
                        // 只对基础速度应用倍率，保持额外效果不变
                        return (baseJumpVelocity * powerMultiplier) + additionalVelocity;
                    }
                    return originalVelocity;
                })
                .orElse(originalVelocity);
    }

    @Inject(method = "getJumpPower()F", at = @At("HEAD"), cancellable = true)
    private void onGetJumpVelocity(CallbackInfoReturnable<Float> cir) {
        if (this.noJumpTick > 0) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        if (this.noJumpTick > 0) {
            this.noJumpTick--;
        }
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide()) {
            PowerHolderComponent.getPowers(entity, TripleJumpPower.class).forEach(TripleJumpPower::tick);
        }
    }

    @Unique
    public int noJumpTick = 0;

    @Override
    public void shape_shifter_curse$setNoJumpTick(int tick) {
        this.noJumpTick = tick;
    }

    @Override
    public int shape_shifter_curse$getNoJumpTick() {
        return this.noJumpTick;
    }
}