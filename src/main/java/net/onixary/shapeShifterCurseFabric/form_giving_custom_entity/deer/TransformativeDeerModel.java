package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class TransformativeDeerModel extends GeoModel<TransformativeDeerEntity> {
    public static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("shape-shifter-curse", "geo/entity/sika_deer_spirit.geo.json");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(("shape-shifter-curse"), "textures/form/form_sika_deer_3/form_sika_deer_3.png");
    public static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(("shape-shifter-curse"), "animations/sika_deer_spirit.animation.json");

    @Override
    public ResourceLocation getModelResource(TransformativeDeerEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(TransformativeDeerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(TransformativeDeerEntity animatable) {
        return ANIMATION;
    }
}
