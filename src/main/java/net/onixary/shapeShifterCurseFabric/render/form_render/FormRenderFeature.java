package net.onixary.shapeShifterCurseFabric.render.form_render;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.onixary.shapeShifterCurseFabric.integration.EMFIntegration;
import net.onixary.shapeShifterCurseFabric.player_form.PlayerFormBodyType;
import net.onixary.shapeShifterCurseFabric.util.FormTextureUtils;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.renderer.entity.ParrotRenderer;
import net.minecraft.client.renderer.entity.state.ParrotRenderState;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import org.joml.Matrix4f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class FormRenderFeature<S extends EntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    public FormRenderFeature(RenderLayerParent<S, M> context) {
        super(context);
    }

    private static final boolean IS_FIRST_PERSON_MOD_LOADED = FabricLoader.getInstance().isModLoaded("firstperson");
    private static final boolean IRISInstalled = FabricLoader.getInstance().isModLoaded("iris");
    private static final boolean ImmediatelyFastInstalled = FabricLoader.getInstance().isModLoaded("immediatelyfast");
    private static final Vector3f SSC_ARM_ORIGIN = new Vector3f(-0.43663f, -0.43706f, -0.36978f);
    private static final Vector3f SSC_ARM_OFFSET = new Vector3f(0.16f, 0.015f, -0.01f);

    private static boolean isSlim(AbstractClientPlayer player) {
        return player.getSkin().model() == PlayerModelType.SLIM;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int i, S entityRenderState, float f, float g) {
        if (!(entityRenderState instanceof AvatarRenderState avatarRenderState)) return;
        Entity entity = Minecraft.getInstance().level.getEntity(avatarRenderState.id);
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (player.isInvisible() || player.isSpectator()) return;
        if (!(getParentModel() instanceof PlayerModel playerModel)) return;
        AvatarRenderer avatarRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        boolean slim = isSlim(player);

        boolean pause = FormTextureUtils.getPlayerForm_Render(player).getBodyType() == PlayerFormBodyType.FERAL;
        if (!pause && IS_FIRST_PERSON_MOD_LOADED
                && Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && player == Minecraft.getInstance().player) {
            pause = true;
        }
        if (pause) EMFIntegration.pauseAllAnimations(player);

        rM_PartA(avatarRenderer, player, playerModel, poseStack, i);

        boolean hasOutline = Minecraft.getInstance().shouldEntityAppearGlowing(player);
        List<FormRenderer> formRendererList = FormRenderUtils.getPlayerAllFormRenderer(player);
        CameraRenderState cameraState = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float limbAngle = avatarRenderState.walkAnimationPos;
        float limbDistance = avatarRenderState.walkAnimationSpeed;

        for (FormRenderer formRenderer : formRendererList) {
            if (formRenderer == null) continue;
            formRenderer.realModel.AnimationSystem.beforeRender(formRenderer, formRenderer.realModel, avatarRenderer, player, poseStack, null, i, limbAngle, limbDistance, partialTick, 0f, f, g);
        }

        for (FormRenderer formRenderer : formRendererList) {
            if (formRenderer == null) {
                continue;
            }
            FormModel formModel = formRenderer.realModel;
            FormAnimatable formAnimatable = formRenderer.realAnimatable;
            formRenderer.setPlayer(player, slim);

            poseStack.pushPose();
            poseStack.mulPose(new Quaternionf().rotateX(180 * Mth.DEG_TO_RAD));
            poseStack.translate(0, -1.51f, 0);
            poseStack.translate(-0.5, -0.5, -0.5);

            submitPass(formRenderer, formAnimatable, poseStack, submitNodeCollector, cameraState, i, partialTick,
                    FormRenderer.CHANNEL_NORMAL, player, limbAngle, limbDistance, f, g);
            if (formModel.getFullBrightTextureResource(slim) != null) {
                // 哨兵值改用合法的满亮 packed light：Integer.MAX_VALUE-1 本身越界
                // （packed light 是 block(4bit<<4)|sky(4bit)，最大值 0xFFFF），过去只是没被写进顶点才没出错。
                submitPass(formRenderer, formAnimatable, poseStack, submitNodeCollector, cameraState, LightCoordsUtil.FULL_BRIGHT, partialTick,
                        FormRenderer.CHANNEL_FULLBRIGHT, player, limbAngle, limbDistance, f, g);
            }
            if (hasOutline) {
                submitPass(formRenderer, formAnimatable, poseStack, submitNodeCollector, cameraState, i, partialTick,
                        FormRenderer.CHANNEL_OUTLINE, player, limbAngle, limbDistance, f, g);
            }

            poseStack.popPose();
        }

        for (FormRenderer formRenderer : formRendererList) {
            if (formRenderer == null) continue;
            formRenderer.realModel.AnimationSystem.afterRender(formRenderer, formRenderer.realModel, avatarRenderer, player, poseStack, null, i, limbAngle, limbDistance, partialTick, 0f, f, g);
            formRenderer.realModel.AnimationSystem.finishRender(formRenderer, formRenderer.realModel, avatarRenderer, player, poseStack, null, i, limbAngle, limbDistance, partialTick, 0f, f, g);
            formRenderer.clearPlayer();
        }

        rM_PartB(avatarRenderer, player, playerModel, avatarRenderState, poseStack, submitNodeCollector, i);

        if (pause) EMFIntegration.resumeAnimations(player);
    }

    private void submitPass(FormRenderer formRenderer, FormAnimatable formAnimatable, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                            CameraRenderState cameraState, int light, float partialTick, int channel, Player player,
                            float limbAngle, float limbDistance, float headYaw, float headPitch) {
        GeoRenderState.Impl rs = formRenderer.createRenderState(formAnimatable, null);
        formRenderer.fillRenderState(formAnimatable, null, rs, partialTick);
        rs.addGeckolibData(DataTickets.PACKED_LIGHT, light);
        rs.addGeckolibData(FormRenderer.TICKET_PLAYER, player);
        rs.addGeckolibData(FormRenderer.TICKET_CHANNEL, channel);
        rs.addGeckolibData(FormRenderer.TICKET_LIMB_ANGLE, limbAngle);
        rs.addGeckolibData(FormRenderer.TICKET_LIMB_DISTANCE, limbDistance);
        rs.addGeckolibData(FormRenderer.TICKET_HEAD_YAW, headYaw);
        rs.addGeckolibData(FormRenderer.TICKET_HEAD_PITCH, headPitch);
        // ⚠ 必须显式把 packedLight 写进 render state：GL5 的 GeoRenderState#getPackedLight 默认值是
        //   FULL_BRIGHT，不写就会让整个形态模型恒满亮、与环境光完全脱钩（白天黑夜都一样亮）。
        //   GL4 时代 light 是 render(...) 的直接实参、没有默认值概念，改成 render state 后极易漏掉这一步。
        //   可对照茧渲染 render/tech/EntityOverlayRenderSystem（那边写了这一行，所以茧是正常的）。
        rs.addGeckolibData(DataTickets.PACKED_LIGHT, light);
        formRenderer.performRenderPass(rs, poseStack, submitNodeCollector, cameraState, null);
    }

    public static void rM_PartA(AvatarRenderer playerEntityRenderer, AbstractClientPlayer player, PlayerModel playerEntityModel, PoseStack matrixStack, int i) {
        if (player.isSpectator()) {
            playerEntityModel.hat.skipDraw = false;
            playerEntityModel.head.skipDraw = false;
            playerEntityModel.body.skipDraw = false;
            playerEntityModel.jacket.skipDraw = false;
            playerEntityModel.leftArm.skipDraw = false;
            playerEntityModel.leftSleeve.skipDraw = false;
            playerEntityModel.rightArm.skipDraw = false;
            playerEntityModel.rightSleeve.skipDraw = false;
            playerEntityModel.leftLeg.skipDraw = false;
            playerEntityModel.leftPants.skipDraw = false;
            playerEntityModel.rightLeg.skipDraw = false;
            playerEntityModel.rightPants.skipDraw = false;
            return;
        }
        List<FormRenderer> formRendererList = FormRenderUtils.getPlayerAllFormRenderer(player);
        boolean hatHidden = !player.isModelPartShown(PlayerModelPart.HAT);
        boolean headHidden = false;
        boolean bodyHidden = false;
        boolean jacketHidden = !player.isModelPartShown(PlayerModelPart.JACKET);
        boolean leftArmHidden = false;
        boolean leftSleeveHidden = !player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        boolean rightArmHidden = false;
        boolean rightSleeveHidden = !player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        boolean leftLegHidden = false;
        boolean leftPantsHidden = !player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        boolean rightLegHidden = false;
        boolean rightPantsHidden = !player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        for (FormRenderer formRenderer : formRendererList) {
            FormModel formModel = (FormModel) formRenderer.getGeoModel();
            hatHidden |= formModel.Hidden_Hat;
            headHidden |= formModel.Hidden_Head;
            bodyHidden |= formModel.Hidden_Body;
            jacketHidden |= formModel.Hidden_Jacket;
            leftArmHidden |= formModel.Hidden_LeftArm;
            leftSleeveHidden |= formModel.Hidden_LeftSleeve;
            rightArmHidden |= formModel.Hidden_RightArm;
            rightSleeveHidden |= formModel.Hidden_RightSleeve;
            leftLegHidden |= formModel.Hidden_LeftLeg;
            leftPantsHidden |= formModel.Hidden_LeftPants;
            rightLegHidden |= formModel.Hidden_RightLeg;
            rightPantsHidden |= formModel.Hidden_RightPants;
        }
        if (hatHidden) playerEntityModel.hat.visible = false;
        if (headHidden) playerEntityModel.head.visible = false;
        if (bodyHidden) playerEntityModel.body.visible = false;
        if (jacketHidden) playerEntityModel.jacket.visible = false;
        if (leftArmHidden) playerEntityModel.leftArm.visible = false;
        if (leftSleeveHidden) playerEntityModel.leftSleeve.visible = false;
        if (rightArmHidden) playerEntityModel.rightArm.visible = false;
        if (rightSleeveHidden) playerEntityModel.rightSleeve.visible = false;
        if (leftLegHidden) playerEntityModel.leftLeg.visible = false;
        if (leftPantsHidden) playerEntityModel.leftPants.visible = false;
        if (rightLegHidden) playerEntityModel.rightLeg.visible = false;
        if (rightPantsHidden) playerEntityModel.rightPants.visible = false;
    }

    public static void rM_PartB(AvatarRenderer playerEntityRenderer, AbstractClientPlayer player, PlayerModel playerEntityModel,
                                AvatarRenderState avatarRenderState, PoseStack matrixStack, SubmitNodeCollector submitNodeCollector, int i) {
        int p = LivingEntityRenderer.getOverlayCoords(avatarRenderState, 0.0F);
        if (player.isSpectator()) {
            return;
        }
        boolean bl2 = avatarRenderState.isInvisibleToPlayer;
        int color = bl2 ? 0x26FFFFFF : 0xFFFFFFFF;
        List<FormRenderer> formRendererList = FormRenderUtils.getPlayerAllFormRenderer(player);
        boolean slim = isSlim(player);
        for (FormRenderer formRenderer : formRendererList) {
            FormModel formModel = (FormModel) formRenderer.getGeoModel();
            Identifier overlayTexture = formModel.getOverlayTextureResource(slim);
            Identifier emissiveTexture = formModel.getEmissiveTextureResource(slim);
            if (overlayTexture != null) {
                RenderType l = (FormRenderUtils.isRenderingInWorld && IRISInstalled) || ImmediatelyFastInstalled
                        ? RenderTypes.entityCutoutZOffset(overlayTexture)
                        : RenderTypes.entityCutout(overlayTexture);
                submitNodeCollector.submitModel(playerEntityModel, avatarRenderState, matrixStack, l, i, p, color, null, avatarRenderState.outlineColor, null);
            }
            if (emissiveTexture != null) {
                RenderType l = RenderTypes.entityTranslucentEmissive(emissiveTexture);
                submitNodeCollector.submitModel(playerEntityModel, avatarRenderState, matrixStack, l, i, p, color, null, avatarRenderState.outlineColor, null);
            }
            playerEntityModel.hat.skipDraw = false;
            playerEntityModel.head.skipDraw = false;
            playerEntityModel.body.skipDraw = false;
            playerEntityModel.jacket.skipDraw = false;
            playerEntityModel.leftArm.skipDraw = false;
            playerEntityModel.leftSleeve.skipDraw = false;
            playerEntityModel.rightArm.skipDraw = false;
            playerEntityModel.rightSleeve.skipDraw = false;
            playerEntityModel.leftLeg.skipDraw = false;
            playerEntityModel.leftPants.skipDraw = false;
            playerEntityModel.rightLeg.skipDraw = false;
            playerEntityModel.rightPants.skipDraw = false;
        }
    }

    public static void rFPM_PartA(AvatarRenderer playerEntityRenderer, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve) {
        List<FormRenderer> formRendererList = FormRenderUtils.getPlayerAllFormRenderer(player);
        PlayerModel playerEntityModel = (PlayerModel) playerEntityRenderer.getModel();
        boolean IsRenderRight = arm.equals(playerEntityModel.rightArm);
        boolean ArmHidden = false;
        boolean SleeveHidden = IsRenderRight ? !player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE) : !player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        for (FormRenderer formRenderer : formRendererList) {
            FormModel formModel = (FormModel) formRenderer.getGeoModel();
            if (IsRenderRight) {
                ArmHidden |= formModel.Hidden_RightArm;
                SleeveHidden |= formModel.Hidden_RightSleeve;
            } else {
                ArmHidden |= formModel.Hidden_LeftArm;
                SleeveHidden |= formModel.Hidden_LeftSleeve;
            }
        }
        arm.visible = !ArmHidden;
        sleeve.visible = !SleeveHidden;
    }

    public static void rFPM_PartB(AvatarRenderer playerEntityRenderer, PoseStack matrices, SubmitNodeCollector submitNodeCollector, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve) {
        boolean IsRenderRight = arm.equals(((PlayerModel) playerEntityRenderer.getModel()).rightArm);
        List<FormRenderer> formRendererList = FormRenderUtils.getPlayerAllFormRenderer(player);
        CameraRenderState cameraState = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean slim = isSlim(player);
        for (FormRenderer formRenderer : formRendererList) {
            if (formRenderer == null) {
                return;
            }
            FormModel formModel = (FormModel) formRenderer.getGeoModel();
            FormAnimatable formAnimatable = formRenderer.realAnimatable;
            formRenderer.setPlayer(player, slim);

            GeoBone armGeoBone = formModel.AnimationSystem.beforeRenderFirstPerson(null, formRenderer, formModel, playerEntityRenderer, player, arm, sleeve);
            String armBoneName = armGeoBone != null ? armGeoBone.name() : null;

            matrices.pushPose();
            matrices.mulPose(new Quaternionf().rotateX(180 * Mth.DEG_TO_RAD));
            matrices.translate(0, -1.51f, 0);
            matrices.translate(SSC_ARM_ORIGIN.x, SSC_ARM_ORIGIN.y, SSC_ARM_ORIGIN.z);
            org.joml.Matrix4f sscEyeToPose = new org.joml.Matrix4f(RenderSystem.getModelViewMatrix()).mul(new org.joml.Matrix4f(matrices.last().pose())).invert();
            Vector3f sscPoseOffset = sscEyeToPose.transformDirection(new Vector3f(SSC_ARM_OFFSET));
            matrices.translate(sscPoseOffset.x, sscPoseOffset.y, sscPoseOffset.z);

            submitArmPass(formRenderer, formAnimatable, matrices, submitNodeCollector, cameraState, light, partialTick,
                    FormRenderer.CHANNEL_NORMAL, player, armBoneName, armGeoBone, arm, sleeve, playerEntityRenderer);
            if (formModel.getFullBrightTextureResource(slim) != null) {
                submitArmPass(formRenderer, formAnimatable, matrices, submitNodeCollector, cameraState, LightCoordsUtil.FULL_BRIGHT, partialTick,
                        FormRenderer.CHANNEL_FULLBRIGHT, player, armBoneName, armGeoBone, arm, sleeve, playerEntityRenderer);
            }

            matrices.popPose();

            Identifier OverlayTextureID = formModel.getOverlayTextureResource(slim);
            if (OverlayTextureID != null) {
                RenderType OverlayLayer = (FormRenderUtils.isRenderingInWorld && IRISInstalled) || ImmediatelyFastInstalled
                        ? RenderTypes.entityCutoutZOffset(OverlayTextureID)
                        : RenderTypes.entityCutout(OverlayTextureID);
                float animProgress = player.hurtTime > 0 ? (float) player.hurtTime - partialTick : 0;
                int OverlayInt = OverlayTexture.pack(OverlayTexture.u(animProgress), OverlayTexture.v(player.hurtTime > 0 || player.deathTime > 0));
                submitNodeCollector.submitModelPart(arm, matrices, OverlayLayer, light, OverlayInt, null);
            }
            formModel.AnimationSystem.afterRenderFirstPerson(armGeoBone, formRenderer, formModel, playerEntityRenderer, player, arm, sleeve);
            formRenderer.clearPlayer();
        }
    }

    private static void submitArmPass(FormRenderer formRenderer, FormAnimatable formAnimatable, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                                      CameraRenderState cameraState, int light, float partialTick, int channel, Player player,
                                      String armBoneName, @Nullable GeoBone armGeoBone, ModelPart arm, ModelPart sleeve, AvatarRenderer renderer) {
        GeoRenderState.Impl rs = formRenderer.createRenderState(formAnimatable, null);
        formRenderer.fillRenderState(formAnimatable, null, rs, partialTick);
        rs.addGeckolibData(DataTickets.PACKED_LIGHT, light);
        rs.addGeckolibData(FormRenderer.TICKET_PLAYER, player);
        rs.addGeckolibData(FormRenderer.TICKET_CHANNEL, channel);
        // 同 submitPass：不写 packedLight 会让第一人称手臂恒满亮（GeoRenderState 默认 FULL_BRIGHT）
        rs.addGeckolibData(DataTickets.PACKED_LIGHT, light);
        // GeckoLib 5.5.1: performRenderPass 的第 5 参由单个 BoneUpdater 变成了
        // List<RenderPassInfo.BoneUpdater<R>>，所以裸 lambda 会报「List 不是函数接口」——
        // 包一层 List.of(...) 即可，lambda 体与元素接口签名（run(RenderPassInfo, BoneSnapshots)）都没变。
        formRenderer.performRenderPass(rs, poseStack, submitNodeCollector, cameraState, List.of((renderPassInfo, snapshots) -> {
            FormModel formModel = formRenderer.realModel;
            formModel.beginRenderPass(snapshots);
            try {
                if (armBoneName != null) {
                    hideNonArmBones(renderPassInfo, snapshots, armBoneName);
                }
                formModel.AnimationSystem.processAnimationFirstPerson(armGeoBone, formRenderer, formModel, renderer, player, arm, sleeve);
            } finally {
                formModel.endRenderPass();
            }
        }));
    }

    private static void hideNonArmBones(RenderPassInfo<?> renderPassInfo, BoneSnapshots snapshots, String armBoneName) {
        BakedGeoModel model = renderPassInfo.model();
        GeoBone armBone = model.getBone(armBoneName).orElse(null);
        if (armBone == null) return;
        Set<GeoBone> ancestors = Collections.newSetFromMap(new IdentityHashMap<>());
        for (GeoBone b = armBone; b != null; b = b.parent()) {
            ancestors.add(b);
        }
        for (GeoBone topBone : model.topLevelBones()) {
            if (ancestors.contains(topBone)) {
                if (topBone != armBone) {
                    snapshots.get(topBone.name()).ifPresent(s -> s.skipRender(true));
                }
            } else {
                snapshots.get(topBone.name()).ifPresent(s -> s.skipRender(true).skipChildrenRender(true));
            }
        }
    }

    public static boolean rSPF(ParrotModel parrotModel, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, AvatarRenderState renderState, Parrot.Variant variant, float yRot, float xRot, boolean leftShoulder) {
        if (Minecraft.getInstance().level == null) {
            return false;
        }
        Entity entity = Minecraft.getInstance().level.getEntity(renderState.id);
        if (!(entity instanceof AbstractClientPlayer player)) {
            return false;
        }
        if (RegPlayerForms.ORIGINAL_BEFORE_ENABLE.isPlayerForm(player)) {
            return false;
        }
        FormRenderer renderer = FormRenderUtils.searchFirstRenderer(player, formRenderer -> {
            if (formRenderer.realModel == null) {
                return false;
            }
            return formRenderer.realModel.AnimationSystem.shouldModifyParrotRenderer(formRenderer, formRenderer.realModel, player, leftShoulder);
        });
        if (renderer == null) {
            return false;
        }
        Matrix4f transform = renderer.realModel.AnimationSystem.getParrotTransform(player, leftShoulder);
        if (transform == null) {
            return false;
        }
        boolean followHead = renderer.realModel.AnimationSystem.shouldParrotFollowHeadRot(leftShoulder);
        poseStack.pushPose();
        poseStack.mulPose(transform);
        ParrotRenderState parrotState = new ParrotRenderState();
        parrotState.pose = ParrotModel.Pose.ON_SHOULDER;
        parrotState.ageInTicks = renderState.ageInTicks;
        parrotState.walkAnimationPos = renderState.walkAnimationPos;
        parrotState.walkAnimationSpeed = renderState.walkAnimationSpeed;
        parrotState.yRot = followHead ? yRot : 0f;
        parrotState.xRot = followHead ? xRot : 0f;
        parrotState.variant = variant;
        submitNodeCollector.submitModel(parrotModel, parrotState, poseStack, parrotModel.renderType(ParrotRenderer.getVariantTexture(variant)), light, OverlayTexture.NO_OVERLAY, renderState.outlineColor, null);
        poseStack.popPose();
        return true;
    }
}
