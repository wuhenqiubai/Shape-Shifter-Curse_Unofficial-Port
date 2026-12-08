package net.onixary.shapeShifterCurseFabric.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ParrotModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.render.form_render.FormRenderFeature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParrotOnShoulderLayer.class)
public class ShoulderParrotFeatureRendererMixin<T extends Player> {
    @Shadow
    @Final
    private ParrotModel model;

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/player/Player;FFFFZ)V", at = @At("HEAD"), cancellable = true)
    private void onRenderShoulderParrot(PoseStack poseStack, MultiBufferSource multiBufferSource, int light,
                                        T player, float limbSwing, float limbSwingAmount, float netHeadYaw, float headPitch, boolean leftShoulder, CallbackInfo ci) {
        if (RegPlayerForms.ORIGINAL_BEFORE_ENABLE.isPlayerForm(player)) {return;}  // 仅当玩家激活Mod后才进行修改
        FormRenderFeature.rSPF(this.model, poseStack, multiBufferSource, light, player, limbSwing, limbSwingAmount, netHeadYaw, headPitch, leftShoulder, ci);
    }
}
