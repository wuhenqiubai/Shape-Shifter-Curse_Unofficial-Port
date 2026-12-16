package net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimStateController;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.client.ShapeShifterCurseFabricClient;
import net.onixary.shapeShifterCurseFabric.data.StaticParams;
import net.onixary.shapeShifterCurseFabric.player_animation.AnimationHolder;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AbstractAnimStateController;
import net.onixary.shapeShifterCurseFabric.player_animation.v3.AnimSystem;
import net.onixary.shapeShifterCurseFabric.player_form.IForm;
import net.onixary.shapeShifterCurseFabric.player_form.RegPlayerForms;
import org.jetbrains.annotations.Nullable;

public class TransformingController extends AbstractAnimStateController {
    public @Nullable AbstractAnimStateController getNowPlayerTransformController(PlayerEntity player, AnimSystem.AnimSystemData data) {
        var stage = ShapeShifterCurseFabricClient.getClientTransformState(player.getUuid());
        return resolve(player, data, ShapeShifterCurseFabricClient.getClientTransformAnimPassTime(player.getUuid()),
                stage.TransformFromForm, stage.TransformToForm);
    }

    static @Nullable AbstractAnimStateController resolve(PlayerEntity player, AnimSystem.AnimSystemData data,
                                                        long elapsed, @Nullable String fromForm, @Nullable String toForm) {
        if (elapsed >= StaticParams.TRANSFORM_FX_DURATION_TOTAL) {
            return null;
        }
        // 形态同步包和渲染层不一定在同一 tick 切换，以变形开始时记录的两端为准。
        boolean isTo = elapsed >= StaticParams.TRANSFORM_FX_DURATION_IN;
        String id = isTo ? toForm : fromForm;
        IForm form = id == null ? data.playerForm : RegPlayerForms.getPlayerFormOrDefault(id, data.playerForm);
        return form.getTransformAnim(player, data, isTo);
    }

    @Override
    public @Nullable AnimationHolder getAnimation(Player player, AnimSystem.AnimSystemData data) {
        AbstractAnimStateController controller = getNowPlayerTransformController(player, data);
        if (controller == null) {
            return null;
        }
        if (!controller.isRegistered(player, data)) {
            controller.registerAnim(player, data);
        }
        return controller.getAnimation(player, data);
    }

    @Override
    public boolean isEnabled(Player player, AnimSystem.AnimSystemData data) {
        return ShapeShifterCurseFabricClient.isClientTransforming(player.getUUID())
                && ShapeShifterCurseFabricClient.getClientTransformAnimPassTime(player.getUUID()) < StaticParams.TRANSFORM_FX_DURATION_TOTAL;
    }
}
