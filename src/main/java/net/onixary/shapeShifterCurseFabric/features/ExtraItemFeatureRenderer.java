package net.onixary.shapeShifterCurseFabric.features;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tr7zw.firstperson.FirstPersonModelCore;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.PlayerFormBodyType;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import net.onixary.shapeShifterCurseFabric.render.form_render.LongNeckRenderUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.util.ClientUtils;
import net.onixary.shapeShifterCurseFabric.util.FormTextureUtils;
import org.jspecify.annotations.NonNull;
import virtuoel.pehkui.api.ScaleTypes;

import java.util.Optional;

@Environment(EnvType.CLIENT)
public class ExtraItemFeatureRenderer <T extends EntityRenderState, M extends EntityModel<T>> extends RenderLayer<T, M> {
    //private final HeldItemRenderer heldItemRenderer;
    private final CustomFeralItemRenderer customFeralItemRenderer;
    private static final boolean IS_FIRST_PERSON_MOD_LOADED = FabricLoader.getInstance().isModLoaded("firstperson");
    private static boolean IS_FIRST_PERSON_MOD_NEW_VERSION = false;
    private static boolean IS_FIRST_PERSON_MOD_VERSION_CHECK_FAIL = false;

    public ExtraItemFeatureRenderer(RenderLayerParent<T, M> context, EntityRenderDispatcher entityRenderDispatcher, FirstPersonHandsAndItemsRenderer itemRenderer) {
        super(context);
        this.customFeralItemRenderer = new CustomFeralItemRenderer(Minecraft.getInstance(), entityRenderDispatcher, itemRenderer);
    }

    static {
        if (IS_FIRST_PERSON_MOD_LOADED) {
            try {
                Optional<ModContainer> FPM_Container = FabricLoader.getInstance().getModContainer("firstperson");
                if (FPM_Container.isPresent()) {
                    IS_FIRST_PERSON_MOD_NEW_VERSION = FPM_Container.get().getMetadata().getVersion().compareTo(Version.parse("2.6.0")) >= 0;
                }
            } catch (Exception e) {
                ShapeShifterCurseFabric.LOGGER.error("Failed to check FirstPerson Mod version");
                IS_FIRST_PERSON_MOD_VERSION_CHECK_FAIL = true;
            }
        }
    }

    @Override
    public void submit(
		    @NonNull PoseStack matrices,
		    @NonNull SubmitNodeCollector vertexConsumers,
		    int light,
		    @NonNull T renderState,
		    float yRot,
		    float xRot
    ) {

        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player != null) {
            IForm curForm = FormTextureUtils.getPlayerForm_Render(player);
            boolean isFeral = curForm.getBodyType() == PlayerFormBodyType.FERAL;

            if (isFeral && Minecraft.getInstance().options.getCameraType().isFirstPerson() && player == Minecraft.getInstance().player && !ClientUtils.isOpenInventoryScreen) {

                if(IS_FIRST_PERSON_MOD_LOADED) {
                    FirstPersonModelCore fpm = FirstPersonModelCore.instance;
                    if (ShapeShifterCurseFabric.clientConfig.enableChangeFPMConfig && !IS_FIRST_PERSON_MOD_VERSION_CHECK_FAIL) {
                        int defaultOffset = IS_FIRST_PERSON_MOD_NEW_VERSION ? 12 : -25;
                        // 梅花鹿低头时，通用四足偏移会让胸背和前腿挡住视野。
                        int offset = FormUtils.EIFNoModifyFPMConfigInFeral.hasFlag(curForm) ? 0 : defaultOffset;
                        var config = fpm.getConfig();
                        config.xOffset = offset;
                        config.sitXOffset = offset;
                        config.sneakXOffset = offset;
                    }

                    // 已知Bug 在开启 FirstPersonModel 并启用时 且在第一人称时 物品位置不对
                    if (LongNeckRenderUtils.isFirstPersonModelActiveForSelf(player)) {
                        // 仅限开启FirstPersonModel时渲染额外物品
                        matrices.pushPose();
                        //var eR = (PlayerEntityRenderer) MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player);
                        // FirstPerson Mod会直接将head.pivot移动到某个非常远的位置来“隐藏”头部，所以需要直接定义好一个固定位置
                        // Vec3d posOffset = new Vec3d(0.0F, 0.0F, 0.0F);
                        // Vec3d rotCenter = ShapeShifterCurseFabric.feralItemCenter;
                        // Pehkui EYE_HEIGHT#getScale() 还会乘上 HEIGHT scale，而 Form 保存的基准值是未乘 HEIGHT
                        // 的 base scale。因此必须用 getBaseScale() 比较同一坐标系下的值，否则 0.9 * 0.55
                        // 会被错误地与 0.6 相减，导致补偿方向和幅度都不正确。
                        // 此处是在 Pehkui 模型缩放矩阵内平移，HEIGHT scale 会在矩阵上自动应用，无需再手动除以它。
                        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
                        float eyeScale = ScaleTypes.EYE_HEIGHT.getScaleData(player).getBaseScale(partialTick);
                        float formEyeScale = curForm.getEyeScale();
                        // Entity feature 渲染坐标的 Y 轴与世界坐标相反：eye height 增加时需要减小局部 Y。
                        float eyeHeightDeltaPixels = (formEyeScale - eyeScale) * 1.62F * 16.0F;
                        Vec3 rotCenter = new Vec3(0.0F, -4.0F + eyeHeightDeltaPixels, -6.0F);
                        matrices.translate(rotCenter.x / 16.0F, rotCenter.y / 16.0F, rotCenter.z / 16.0F);
                        //Vec3d posOffset = ShapeShifterCurseFabric.feralItemPosOffset;
                        Vec3 posOffset = new Vec3(-12.0F, 15.0F, 4.0F);
                        matrices.rotate(Axis.YP.rotationDegrees(yRot));
                        matrices.rotate(Axis.XP.rotationDegrees(xRot));
                        matrices.rotate(Axis.ZP.rotationDegrees(240.0F));
                        matrices.translate(posOffset.x / 16.0F, posOffset.y / 16.0F, posOffset.z / 16.0F);
                        float pitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
                        float equipProgress = 1.0F - Mth.lerp(partialTick, customFeralItemRenderer.prevEquipProgressMainHand, customFeralItemRenderer.equipProgressMainHand);
                        // 调用第一人称物品渲染逻辑
                        customFeralItemRenderer.renderFirstPersonItem(
                                player,
                                partialTick,
                                pitch,
                                InteractionHand.MAIN_HAND,
                                player.getSwingAnimation(partialTick),
                                player.getMainHandItem(),
                                equipProgress,
                                matrices,
                                vertexConsumers,
                                light
                        );
                        matrices.popPose();
                    }
                }
            }
        }
    }
}
