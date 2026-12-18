package net.onixary.shapeShifterCurseFabric.render.form_render;

import com.geckolib.cache.model.GeoBone;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@SuppressWarnings("removal")
public interface IModelAnimationSystem {
    public void loadConfig(@Nullable JsonObject json);

    public default void beforeRender(FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, PoseStack matrices, MultiBufferSource vertexConsumers, int light, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {}

    public void processAnimation(FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch);

    public default void afterRender(FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, PoseStack matrices, MultiBufferSource vertexConsumers, int light, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {}

    public default void finishRender(FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, PoseStack matrices, MultiBufferSource vertexConsumers, int light, float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {}

    public default @Nullable GeoBone beforeRenderFirstPerson(@Nullable GeoBone geoBone, FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, ModelPart arm, ModelPart sleeve) { return geoBone; }

    public @Nullable GeoBone processAnimationFirstPerson(@Nullable GeoBone geoBone, FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, ModelPart arm, ModelPart sleeve);

    public default @Nullable GeoBone afterRenderFirstPerson(@Nullable GeoBone geoBone, FormRenderer formRenderer, FormModel model, AvatarRenderer renderer, Player player, ModelPart arm, ModelPart sleeve) { return geoBone; }

    public default boolean shouldModifyParrotRenderer(FormRenderer formRenderer, FormModel model, Player player, boolean leftShoulder) { return false; }

    public default void rendererParrot(FormRenderer formRenderer, FormModel model, Player player, ParrotModel parrotModel, PoseStack matrices, SubmitNodeCollector collector, int light, Parrot.Variant variant, float yRot, float xRot, float limbSwing, float limbSwingAmount, float ageInTicks, boolean leftShoulder) {}

    public default @Nullable Matrix4f getParrotTransform(Player player, boolean leftShoulder) { return null; }

    public default boolean shouldParrotFollowHeadRot(boolean leftShoulder) { return true; }
}