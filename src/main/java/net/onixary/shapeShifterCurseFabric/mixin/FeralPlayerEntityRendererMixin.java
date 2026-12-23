package net.onixary.shapeShifterCurseFabric.mixin;


import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.PlayerFormBodyType;
import net.onixary.shapeShifterCurseFabric.util.FormTextureUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 取消feral的潜行下压
@Environment(EnvType.CLIENT) // 仅客户端渲染逻辑
@Mixin(PlayerRenderer.class)
public abstract class FeralPlayerEntityRendererMixin {

    /**
     * 取消潜行时的模型下压动画
     */
    @Inject(method = "getRenderOffset*", at = @At("RETURN"), cancellable = true)
    private void cancelSneakOffset(@Coerce Entity entity, float f, CallbackInfoReturnable<Vec3> cir)
    {
        if (entity instanceof AbstractClientPlayer player) {
            IForm curForm = FormTextureUtils.getPlayerForm_Render(player);
            boolean isFeral = curForm.getBodyType() == PlayerFormBodyType.FERAL;
            if (isFeral) {
                cir.setReturnValue(Vec3.ZERO);
            }
        }
    }
}