package net.onixary.shapeShifterCurseFabric.mixin.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ParrotOnShoulderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.onixary.shapeShifterCurseFabric.render.form_render.FormRenderer;
import net.onixary.shapeShifterCurseFabric.render.form_render.FormRenderUtils;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.render.form_render.FormRenderFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParrotOnShoulderLayer.class)
public abstract class ShoulderParrotFeatureRendererMixin {
    @Shadow
    @Final
    private ParrotModel model;

    @Inject(method = "submitOnShoulder", at = @At("HEAD"), cancellable = true)
    private void onRenderShoulderParrot(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                                        Parrot.Variant variant, float yRot, float xRot, boolean leftShoulder, CallbackInfo ci) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        Entity entity = Minecraft.getInstance().level.getEntity(state.id);
        if (!(entity instanceof AbstractClientPlayer player)) {
            return;
        }
        FormRenderer renderer = FormRenderUtils.searchFirstRenderer(player, formRenderer ->
                formRenderer.realModel != null && formRenderer.realModel.AnimationSystem.shouldModifyParrotRenderer(formRenderer, formRenderer.realModel, player, leftShoulder));
        if (renderer == null) {
            return;
        }
        renderer.realModel.AnimationSystem.rendererParrot(renderer, renderer.realModel, player, this.model, poseStack, collector, light,
                variant, yRot, xRot, state.walkAnimationPos, state.walkAnimationSpeed, state.ageInTicks, leftShoulder);
        ci.cancel();
    }
}
