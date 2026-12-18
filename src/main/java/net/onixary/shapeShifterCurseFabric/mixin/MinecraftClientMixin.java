package net.onixary.shapeShifterCurseFabric.mixin;


import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.onixary.shapeShifterCurseFabric.additional_power.NoSaddleRidingPower;
import net.onixary.shapeShifterCurseFabric.additional_power.VirtualShieldPower;
import net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer.TransformativeDeerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {
    @Shadow
    public LocalPlayer player;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void ssc$preventGuardedAttack(CallbackInfoReturnable<Boolean> cir) {
        if (VirtualShieldPower.blocksInteractions(player)) cir.setReturnValue(false);
    }

    @Inject(method = {"startUseItem"}, at = @At("HEAD"), cancellable = true)
    private void ssc$preventGuardedUse(CallbackInfo ci) {
        if (VirtualShieldPower.blocksInteractions(player)) ci.cancel();
    }

    @ModifyExpressionValue(method = "startUseItem", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;hitResult:Lnet/minecraft/world/phys/HitResult;"))
    private HitResult ssc$deerInteraction(HitResult original, @Share("deerUse") LocalRef<HitResult> useTarget) {
        if (original == null) return null;
        // Use the same result for both hands without changing the attack/mining target.
        if (useTarget.get() == null) {
            Minecraft client = (Minecraft) (Object) this;
            Entity camera = client.getCameraEntity();
            if (camera == null || client.gameMode == null) return original;
            double reach = player != null ? player.entityInteractionRange() : 3.0;
            useTarget.set(TransformativeDeerEntity.interactionTarget(camera,
                    camera.getEyePosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(true)), original, reach));
        }
        return useTarget.get();
    }

    @WrapOperation(method = "startUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult ssc$skipBlockedMountSwing(MultiPlayerGameMode manager, Player player,
                                                        Entity target, EntityHitResult hitResult, InteractionHand hand, Operation<InteractionResult> original) {
        boolean blockedMount = NoSaddleRidingPower.shouldSuppressMountSwing(player, target, hand);
        InteractionResult result = original.call(manager, player, target, hitResult, hand);
        // 保留原版交互结果的消耗语义，避免继续使用手中物品或触发副手。
        return blockedMount && result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.PREDICTED ? InteractionResult.CONSUME : result;
    }

    @ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
    private boolean ssc$stopGuardedMining(boolean breaking) {
        // Treat raising the guard like releasing attack so vanilla cancels mining in progress.
        return breaking && !VirtualShieldPower.blocksInteractions(player);
    }
}
