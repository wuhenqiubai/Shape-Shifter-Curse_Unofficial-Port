package net.onixary.shapeShifterCurseFabric.render.form_render;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.Mth;
import com.mojang.datafixers.util.Pair;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.util.FormTextureUtils;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class FormRenderUtils {
    public static final HashMap<Identifier, Supplier<IModelAnimationSystem>> modelAnimationSystemRegistry = new HashMap<>();
    public static final HashMap<Identifier, Predicate<Player>> conditionRegistry = new HashMap<>();
    static {
        registerCondition(ShapeShifterCurseFabric.identifier("always_true"), player -> true);
        registerCondition(ShapeShifterCurseFabric.identifier("always_false"), player -> false);
        registerCondition(ShapeShifterCurseFabric.identifier("is_sneaking"), Entity::isShiftKeyDown);
        registerCondition(ShapeShifterCurseFabric.identifier("is_sprinting"), Entity::isSprinting);
    }

    public static void registerCondition(Identifier Identifier, Predicate<Player> condition) {
        conditionRegistry.put(Identifier, condition);
    }

    public static boolean isRenderingInWorld = false;

    // { "layer(slot)": {"form": formRenderer} }
    public static final HashMap<Identifier, HashMap<Identifier, FormRenderer>> formRendererRegistry = new HashMap<>();

    public static final Identifier DEFAULT_MAS = register_MAS(ShapeShifterCurseFabric.identifier("default"), DefaultModelAnimationSystem::new);

    public static class BoneBipedState {
        public final float x;
        public final float y;
        public final float z;
        public final float rot_x;
        public final float rot_y;
        public final float rot_z;
        public final float pivot_x;
        public final float pivot_y;
        public final float pivot_z;
        public final float scale_x;
        public final float scale_y;
        public final float scale_z;

        private @Nullable ModelPart cachedPart = null;
        @SuppressWarnings("removal")
        private @Nullable GeoBone cachedBone = null;

        public BoneBipedState(float x, float y, float z, float rot_x, float rot_y, float rot_z, float pivot_x, float pivot_y, float pivot_z, float scale_x, float scale_y, float scale_z) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.rot_x = rot_x;
            this.rot_y = rot_y;
            this.rot_z = rot_z;
            this.pivot_x = pivot_x;
            this.pivot_y = pivot_y;
            this.pivot_z = pivot_z;
            this.scale_x = scale_x;
            this.scale_y = scale_y;
            this.scale_z = scale_z;
        }

        public BoneBipedState(ModelPart part) {
            this(0f, 0f, 0f, part.xRot, part.yRot, part.zRot, part.x, part.y, part.z, part.xScale, part.yScale, part.zScale);
            this.cachedPart = part;
        }

        @SuppressWarnings("removal")
        public BoneBipedState(GeoBone bone) {
            this(getTranslateOrZero(bone.frameSnapshot, 0), getTranslateOrZero(bone.frameSnapshot, 1), getTranslateOrZero(bone.frameSnapshot, 2),
                 getRotOrZero(bone.frameSnapshot, 0), getRotOrZero(bone.frameSnapshot, 1), getRotOrZero(bone.frameSnapshot, 2),
                 bone.pivotX(), bone.pivotY(), bone.pivotZ(),
                 getScaleOrOne(bone.frameSnapshot, 0), getScaleOrOne(bone.frameSnapshot, 1), getScaleOrOne(bone.frameSnapshot, 2));
            this.cachedBone = bone;
        }

        private static float getTranslateOrZero(@Nullable BoneSnapshot s, int index) {
            if (s == null) return 0f;
            return switch (index) {
                case 0 -> s.getTranslateX();
                case 1 -> s.getTranslateY();
                default -> s.getTranslateZ();
            };
        }

        private static float getRotOrZero(@Nullable BoneSnapshot s, int index) {
            if (s == null) return 0f;
            return switch (index) {
                case 0 -> s.getRotX();
                case 1 -> s.getRotY();
                default -> s.getRotZ();
            };
        }

        private static float getScaleOrOne(@Nullable BoneSnapshot s, int index) {
            if (s == null) return 1f;
            return switch (index) {
                case 0 -> s.getScaleX();
                case 1 -> s.getScaleY();
                default -> s.getScaleZ();
            };
        }

        public void apply(ModelPart part) {
            part.xRot = rot_x;
            part.yRot = rot_y;
            part.zRot = rot_z;
            part.x = pivot_x;
            part.y = pivot_y;
            part.z = pivot_z;
            part.xScale = scale_x;
            part.yScale = scale_y;
            part.zScale = scale_z;
        }

        @SuppressWarnings("removal")
        public void apply(GeoBone bone) {
            BoneSnapshot s = bone.frameSnapshot;
            if (s == null) {
                s = BoneSnapshot.create(bone);
                bone.frameSnapshot = s;
            }
            s.setTranslation(x, y, z);
            s.setRotation(rot_x, rot_y, rot_z);
            s.setScale(scale_x, scale_y, scale_z);
        }

        public void restore() {
            if (cachedPart != null) {
                apply(cachedPart);
            }
            if (cachedBone != null) {
                apply(cachedBone);
            }
        }
    }

    public static void onClientInit() {
        LevelRenderEvents.END_MAIN.register(context -> isRenderingInWorld = false);
        LevelRenderEvents.START_MAIN.register(context -> isRenderingInWorld = true);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new FormModelResourceReloadListener());
    }

    public static Identifier register_MAS(Identifier id, Supplier<IModelAnimationSystem> supplier) {
        modelAnimationSystemRegistry.put(id, supplier);
        return id;
    }

    public static @Nullable IModelAnimationSystem get_MAS(Identifier id, @Nullable JsonObject json) {
	    if (id == null) {
		    return null;
	    }

        @Nullable Supplier<IModelAnimationSystem> supplier = modelAnimationSystemRegistry.get(id);
        if (supplier != null) {
	        try {
		        IModelAnimationSystem system = supplier.get();
		        if (system != null) {
			        system.loadConfig(json);
			        return system;
		        }
	        } catch (Exception e) {
		        ShapeShifterCurseFabric.LOGGER.warn("Failed to create or configure animation system for Identifier: {}", id, e);
	        }
        }
        return null;
    }

    public static void registerFormRenderer(Identifier slotID, Identifier formID, FormRenderer renderer) {
        formRendererRegistry.computeIfAbsent(slotID, k -> new HashMap<>()).put(formID, renderer);
    }

    public static @Nullable FormRenderer getFormRenderer(Identifier slotID, Identifier formID) {
        return formRendererRegistry.getOrDefault(slotID, new HashMap<>()).get(formID);
    }

    public static void loadFormRenderer(Identifier slotID, Identifier formID, FormRenderer renderer) {
        formRendererRegistry.computeIfAbsent(slotID, k -> new HashMap<>()).put(formID, renderer);
    }

    public static Vec3 getPartPosition(ModelPart part) {
        return new Vec3(part.x, part.y, part.z).reverse();
    }

    public static Vec3 getPartRotation(ModelPart part) {
        return new Vec3(wrapRadians(part.xRot), wrapRadians(part.yRot), wrapRadians(part.zRot));
    }

    private static float wrapRadians(float v) {
        float twoPi = Mth.TWO_PI;
        float pi = Mth.PI;
        float wrapped = (v % twoPi + twoPi) % twoPi;
        return wrapped >= pi ? wrapped - twoPi : wrapped;
    }

    @SuppressWarnings("removal")
    public static PoseStack computeModelMatrixStack(GeoBone bone) {
        PoseStack matrices = new PoseStack();
        if (bone == null) return matrices;
        List<GeoBone> chain = new ArrayList<>();
        for (GeoBone b = bone; b != null; b = b.parent()) {
            chain.add(b);
        }
        Collections.reverse(chain);
        // matrices.translate(0.5F, 0.51F, 0.5F);
        for (int i = 0; i < chain.size(); i++) {
            GeoBone b = chain.get(i);
            BoneSnapshot s = b.frameSnapshot;
            float posX = s != null ? s.getTranslateX() : 0f;
            float posY = s != null ? s.getTranslateY() : 0f;
            float posZ = s != null ? s.getTranslateZ() : 0f;
            float rotX = s != null ? s.getRotX() : 0f;
            float rotY = s != null ? s.getRotY() : 0f;
            float rotZ = s != null ? s.getRotZ() : 0f;
            float scaleX = s != null ? s.getScaleX() : 1f;
            float scaleY = s != null ? s.getScaleY() : 1f;
            float scaleZ = s != null ? s.getScaleZ() : 1f;
            matrices.translate(-posX, posY, posZ);
            matrices.translate(b.pivotX(), b.pivotY(), b.pivotZ());
            matrices.rotate(Axis.ZP.rotation(rotZ));
            matrices.rotate(Axis.YP.rotation(rotY));
            matrices.rotate(Axis.XP.rotation(rotX));
            matrices.scale(scaleX, scaleY, scaleZ);
            if (i < chain.size() - 1) {
                matrices.translate(-b.pivotX(), -b.pivotY(), -b.pivotZ());
            }
        }
        return matrices;
    }

    @SuppressWarnings("removal")
    public static PoseStack computeModelMatrixStack(GeoBone bone, DefaultModelAnimationSystem.partTransform transform) {
        PoseStack matrices = new PoseStack();
        if (bone == null) return matrices;
        List<GeoBone> chain = new ArrayList<>();
        for (GeoBone b = bone; b != null; b = b.parent()) {
            chain.add(b);
        }
        Collections.reverse(chain);
        for (int i = 0; i < chain.size(); i++) {
            GeoBone b = chain.get(i);
            BoneSnapshot s = b.frameSnapshot;
            float posX = s != null ? s.getTranslateX() : 0f;
            float posY = s != null ? s.getTranslateY() : 0f;
            float posZ = s != null ? s.getTranslateZ() : 0f;
            float rotX = s != null ? s.getRotX() : 0f;
            float rotY = s != null ? s.getRotY() : 0f;
            float rotZ = s != null ? s.getRotZ() : 0f;
            float scaleX = s != null ? s.getScaleX() : 1f;
            float scaleY = s != null ? s.getScaleY() : 1f;
            float scaleZ = s != null ? s.getScaleZ() : 1f;
            float pivotX = b.pivotX();
            float pivotY = b.pivotY();
            float pivotZ = b.pivotZ();
            if (i == chain.size() - 1) {
                posX += transform.pos.x();
                posY += transform.pos.y();
                posZ += transform.pos.z();
                rotX += transform.rot.x();
                rotY += transform.rot.y();
                rotZ += transform.rot.z();
                pivotX += transform.pivot.x();
                pivotY += transform.pivot.y();
                pivotZ += transform.pivot.z();
            }
            matrices.translate(-posX, posY, posZ);
            matrices.translate(pivotX, pivotY, pivotZ);
            matrices.rotate(Axis.ZP.rotation(rotZ));
            matrices.rotate(Axis.YP.rotation(rotY));
            matrices.rotate(Axis.XP.rotation(rotX));
            matrices.scale(scaleX, scaleY, scaleZ);
            if (i < chain.size() - 1) {
                matrices.translate(-pivotX, -pivotY, -pivotZ);
            }
        }
        return matrices;
    }

    public static Vec3 getPartScale(ModelPart part) {
        return new Vec3(part.xScale, part.yScale, part.zScale);
    }

    public static @Nullable FormRenderer searchFirstRenderer(Player player, Predicate<FormRenderer> predicate) {
        return getPlayerAllFormRenderer(player).stream().filter(predicate).findFirst().orElse(null);
    }

    /*
    // 暂时废弃 有渲染Bug 用于后续参考逻辑
    // Origins 版本核心 如果需要重构形态系统需要重新写一份这个函数
    public static List<FormRenderer> getPlayerAllFormRenderer(Player player) {
        if (FormTextureUtils.useTempFormModel && Objects.equals(player, Minecraft.getInstance().player)) {
            List<FormRenderer> formRenderers = new ArrayList<>();
            Identifier formID = FormTextureUtils.tempFormModelProcessor.getLayerID();
            FormRenderer formRenderer = FormRenderUtils.getFormRenderer(Identifier.fromNamespaceAndPath("origins", "origin"), formID);
            if (formRenderer == null) {
                ShapeShifterCurseFabric.LOGGER.warn("ShapeShifterCurseFabric: PlayerFormDynamic.ModelID is not null, but the model is not registered: {}", formID);
                return new ArrayList<>();
            }
            formRenderers.add(formRenderer);
            return formRenderers;
        }
        try {
            // IForm playerFormBase = FormUtils.getPlayerForm(player);
            // if (playerFormBase instanceof DynamicForm pfd) {
            //     List<FormRenderer> formRenderers = new ArrayList<>();
            //     Pair<Identifier, Identifier> currentLayer = pfd.getCurrentRenderLayer();
            //     if (currentLayer != null) {
            //         FormRenderer formRenderer = FormRenderUtils.getFormRenderer(currentLayer.getLeft(), currentLayer.getRight());
            //         if (formRenderer == null) {
            //             ShapeShifterCurseFabric.LOGGER.warn("ShapeShifterCurseFabric: PlayerFormDynamic.layerRenderOverwrite is not null, but the model is not registered: {} - {}", currentLayer.getLeft(), currentLayer.getRight());
            //             return new ArrayList<>();
            //         }
            //         formRenderers.add(formRenderer);
            //         return formRenderers;
            //     }
            // }
            IForm playerFormBase = FormUtils.getPlayerForm(player);
            Pair<Identifier, Identifier> currentLayer = playerFormBase.getRenderLayerOverride();
            if (currentLayer != null) {
                List<FormRenderer> formRenderers = new ArrayList<>();
                FormRenderer formRenderer = FormRenderUtils.getFormRenderer(currentLayer.getFirst(), currentLayer.getSecond());
                if (formRenderer == null) {
                    ShapeShifterCurseFabric.LOGGER.warn("ShapeShifterCurseFabric: IForm.layerRenderOverwrite is not null, but the model is not registered: {} - {}", currentLayer.getFirst(), currentLayer.getSecond());
                    return new ArrayList<>();
                }
                formRenderers.add(formRenderer);
                return formRenderers;
            }
        } catch (Exception ignored) {}
        PlayerOriginComponent poc = (PlayerOriginComponent) ModComponents.ORIGIN.get(player);
        HashMap<OriginLayer, Origin> OriginData = poc.getOrigins();
        List<FormRenderer> formRenderers = new ArrayList<>();
        for (Map.Entry<OriginLayer, Origin> entry : OriginData.entrySet()) {
            Identifier layer = entry.getKey().getIdentifier();
            Identifier form = entry.getValue().getIdentifier();
            FormRenderer formRenderer = FormRenderUtils.getFormRenderer(layer, form);
            if (formRenderer != null) {
                formRenderers.add(formRenderer);
            }
        }
        return formRenderers;
    }
     */


    // 由于服务器端有时没有同步Origins的数据 所以先临时删掉多重layer的功能 改为直接由Form Class提供数据 但是这个功能后续得加 得等剔除Origins
    public static List<FormRenderer> getPlayerAllFormRenderer(Player player) {
        if (FormTextureUtils.useTempFormModel && Objects.equals(player, Minecraft.getInstance().player)) {
            List<FormRenderer> formRenderers = new ArrayList<>();
            Identifier formID = FormTextureUtils.tempFormModelProcessor.getLayerID();
            FormRenderer formRenderer = FormRenderUtils.getFormRenderer(Identifier.fromNamespaceAndPath("origins", "origin"), formID);
            if (formRenderer == null) {
                return new ArrayList<>();
            }
            formRenderers.add(formRenderer);
            return formRenderers;
        }
        List<FormRenderer> formRenderers = new ArrayList<>();
        try {
            IForm form = FormUtils.getPlayerForm(player);
            Pair<Identifier, Identifier> layerOverride = form.getRenderLayerOverride();
            if (layerOverride != null) {
                FormRenderer formRenderer = FormRenderUtils.getFormRenderer(layerOverride.getFirst(), layerOverride.getSecond());
                if (formRenderer != null) {
                    formRenderers.add(formRenderer);
                } else {
                    ShapeShifterCurseFabric.LOGGER.warn("IForm.layerRenderOverwrite is not null, but the model is not registered: {} - {}", layerOverride.getFirst(), layerOverride.getSecond());
                }
                return formRenderers;
            }
            Pair<Identifier, Identifier> currentLayer = form.getFormLayer();
            if (currentLayer != null) {
                FormRenderer formRenderer = FormRenderUtils.getFormRenderer(currentLayer.getFirst(), currentLayer.getSecond());
                if (formRenderer != null) {
                    formRenderers.add(formRenderer);
                } else {
                    ShapeShifterCurseFabric.LOGGER.warn("IForm.formLayer is not null, but the model is not registered: {} - {}", currentLayer.getFirst(), currentLayer.getSecond());
                }
                return formRenderers;
            }
        } catch (Exception ignored) {}
        return formRenderers;
    }
}