package net.onixary.shapeShifterCurseFabric.player_form.forms;

import net.minecraft.resources.ResourceLocation;
import net.onixary.shapeShifterCurseFabric.player_form.NormalForm;

public class Form_SikaDeer2 extends NormalForm {
    public Form_SikaDeer2(ResourceLocation formID) {
        super(formID);
    }

//    @Override
//    public @Nullable AbstractAnimStateController getAnimStateController(PlayerEntity player, AnimSystem.AnimSystemData animSystemData, @NotNull Identifier animStateID) {
//        @Nullable AnimStateEnum animStateEnum = AnimStateEnum.getStateEnum(animStateID);
//        if (animStateEnum != null) {
//            switch (animStateEnum) {
//                case ANIM_STATE_IDLE:
//                    return Form_FamiliarFox2.IDLE_CONTROLLER;
//                case ANIM_STATE_RIDE:
//                    return Form_SnowFox2.RIDE_CONTROLLER;
//                default:
//                    return null;
//            }
//        }
//        return super.getAnimStateController(player, animSystemData, animStateID);
//    }
}
