package net.onixary.shapeShifterCurseFabric.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.animal.parrot.Parrot;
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
public class ShoulderParrotFeatureRendererMixin {
    @Shadow
    @Final
    private ParrotModel model;

    @Inject(method = "submitOnShoulder", at = @At("HEAD"), cancellable = true)
    private void onSubmitShoulderParrot(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light,
                                        AvatarRenderState renderState, Parrot.Variant variant, float yRot, float xRot, boolean leftShoulder, CallbackInfo ci) {
        if (!FormRenderFeature.rSPF(this.model, poseStack, submitNodeCollector, light, renderState, variant, yRot, xRot, leftShoulder)) {
            return;
        }
        ci.cancel();
    }
}
