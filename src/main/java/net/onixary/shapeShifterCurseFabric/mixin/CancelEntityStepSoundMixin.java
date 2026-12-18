package net.onixary.shapeShifterCurseFabric.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.onixary.shapeShifterCurseFabric.additional_power.NoStepSoundPower;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class CancelEntityStepSoundMixin {
    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void shapeShifter$playerStepSound(BlockPos pos, BlockState blockState, CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            var power = NoStepSoundPower.getActive(player);
            if (power != null) {
                power.playReplacement();
                ci.cancel();
            }
        }
    }

    // PlayerEntity bypasses playStepSound for layered surfaces. Replace both layers with one step.
    @Inject(method = "playCombinationStepSounds", at = @At("HEAD"), cancellable = true)
    private void shapeShifter$combinedStepSound(CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            var power = NoStepSoundPower.getActive(player);
            if (power != null && power.playReplacement()) ci.cancel();
        }
    }
}
