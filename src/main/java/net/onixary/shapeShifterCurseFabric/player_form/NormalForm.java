package net.onixary.shapeShifterCurseFabric.player_form;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.perk.RegPerks;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimSystem;
import net.onixary.shapeShifterCurseFabric.player_form.utils.FormUtils;
import net.onixary.shapeShifterCurseFabric.player_form.utils.PlayerFormComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleTypes;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;

public class NormalForm implements IForm {
    private final ResourceLocation FORM_ID;
    private IFormGroup formGroup = null;
    private int formTier = -2;
    private Set<String> formFlag = Set.of();
    private PlayerFormBodyType bodyType = PlayerFormBodyType.NORMAL;
    private @Nullable Consumer<Player> applyScaleFunc = null;
    private float formEyeScale = Float.NaN;
    private boolean powerAnimRegistered = false;
    private ResourceLocation perkTreeID = RegPerks.EMPTY_PERK_TREE;

    public static final BiFunction<Float, Float, Consumer<Player>> NORMAL_SCALE_FUNC_BUILDER =
            (scale, eyeScale) -> buildScaleFunc(scale, eyeScale, eyeScale, 1.0f);

    public static final Consumer<Player> RESET_SCALE_FUNC = NORMAL_SCALE_FUNC_BUILDER.apply(1.0f, 1.0f);

    private static Consumer<Player> buildScaleFunc(float scale, float eyeScale, float hitboxHeightScale, float hitboxWidthScale) {
        return player -> {
            setPersistentScale(ScaleTypes.WIDTH.getScaleData(player), scale);
            setPersistentScale(ScaleTypes.HEIGHT.getScaleData(player), scale);
            setPersistentScale(ScaleTypes.EYE_HEIGHT.getScaleData(player), eyeScale);
            setPersistentScale(ScaleTypes.HITBOX_HEIGHT.getScaleData(player), hitboxHeightScale);
            setPersistentScale(ScaleTypes.HITBOX_WIDTH.getScaleData(player), hitboxWidthScale);
        };
    }

    private static void setPersistentScale(ScaleData data, float scale) {
        data.setScale(scale);
        data.setPersistence(true);
    }

    public NormalForm(ResourceLocation formID) {
        this.FORM_ID = formID;
    }

    @Override
    public @NotNull ResourceLocation getFormID() {
        return this.FORM_ID;
    }

    @Override
    public @NotNull Set<String> getFormFlag() {
        return this.formFlag;
    }

    public NormalForm formFlag(String... flag) {
        this.formFlag = Set.of(flag);
        return this;
    }

    public NormalForm formFlag(FormUtils.FlagData... flag) {
        Set<String> flagSet = new HashSet<>();
        for (FormUtils.FlagData flagData : flag) {
            flagSet.add(flagData.flag());
        }
        this.formFlag = Set.copyOf(flagSet);
        return this;
    }

    public NormalForm appendFlag(FormUtils.FlagData... flag) {
        Set<String> flagSet = new HashSet<>(this.formFlag);
        for (FormUtils.FlagData flagData : flag) {
            flagSet.add(flagData.flag());
        }
        this.formFlag = Set.copyOf(flagSet);
        return this;
    }

    @Override
    public int getFormTier() {
        return this.formTier;
    }

    @Override
    public @Nullable IFormGroup getFormGroup() {
        return formGroup;
    }

    @Override
    public void setFormGroup(IFormGroup group, int formTier) {
        this.formGroup = group;
        this.formTier = formTier;
    }

    @Override
    public @NotNull Tuple<ResourceLocation, ResourceLocation> getFormLayer() {
        return new Tuple<>(ResourceLocation.fromNamespaceAndPath("origins", "origin"), ResourceLocation.fromNamespaceAndPath(this.FORM_ID.getNamespace(), "form_" + this.FORM_ID.getPath()));
    }

    @Override
    public @NotNull PlayerFormBodyType getBodyType() {
        return this.bodyType;
    }

    public NormalForm bodyType(PlayerFormBodyType bodyType) {
        this.bodyType = bodyType;
        return this;
    }

    @Override
    public @Nullable IForm getNextForm(Player player, ITransformReason reason) {
        return null;
    }

    @Override
    public @Nullable IForm getPrevForm(Player player, ITransformReason reason) {
        return null;
    }

    @Override
    public void applyScale(Player player) {
        if (this.applyScaleFunc != null) {
            this.applyScaleFunc.accept(player);
            return;
        }
    }

    public NormalForm applyScaleFunc(Consumer<Player> func) {
        this.applyScaleFunc = func;
        return this;
    }

    /** 与原双参数构建器一致，碰撞箱高度沿用视线倍率。 */
    public NormalForm applyScaleFunc(float scale, float eyeScale) {
        return applyScaleFunc(NORMAL_SCALE_FUNC_BUILDER.apply(scale, eyeScale));
    }

    /** 视线和碰撞箱高度倍率分别作用于整体缩放后的高度。 */
    public NormalForm applyScaleFunc(float scale, float eyeScale, float hitboxHeightScale) {
        return applyScaleFunc(scale, eyeScale, hitboxHeightScale, 1.0f);
    }

    /** 碰撞箱宽高倍率叠加在整体缩放上，不影响模型。站立宽度为 0.6 × scale × hitboxWidthScale 格。 */
    public NormalForm applyScaleFunc(float scale, float eyeScale, float hitboxHeightScale, float hitboxWidthScale) {
        return applyScaleFunc(buildScaleFunc(scale, eyeScale, hitboxHeightScale, hitboxWidthScale));
    }

    public NormalForm OverwriteEyeScale(float eyeScale) {
        this.formEyeScale = eyeScale;
        return this;
    }

    @Override
    public float getEyeScale() {
        if (!Float.isNaN(this.formEyeScale)) {
            return this.formEyeScale;
        }
        return this.getBodyType() == PlayerFormBodyType.FERAL ? 0.6f : 1.0f;
    }

    // 所有形态必须重载 equals 函数 由于IForm是接口 没法重载Object的函数
    @Override
    public boolean equals(Object obj) {
        if (obj instanceof IForm iForm) {
            return this.isEquals(iForm);
        }
        return false;
    }

    @Override
    public void registerPowerAnim(Player player, AnimSystem.AnimSystemData animSystemData) {
        powerAnimRegistered = true;
        return;
    }

    @Override
    public boolean isPowerAnimRegistered(Player player, AnimSystem.AnimSystemData animSystemData) {
        return powerAnimRegistered;
    }

    @Override
    public void onTransform_Finish(Player player) {
        PlayerFormComponent pfc = PlayerFormComponent.COMPONENT.get(player);
        pfc.setFallbackForm(null);
    }

    public NormalForm perkTree(ResourceLocation perkTreeID) {
        this.perkTreeID = perkTreeID;
        return this;
    }

    @Override
    public ResourceLocation getPerkTreeID() {
        return this.perkTreeID;
    }
}