package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class TransformativeDeerModel extends GeoModel<TransformativeDeerEntity> {
    public static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("shape-shifter-curse", "geo/entity/test_tmob.geo.json");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(("shape-shifter-curse"), "textures/entity/mob/test_tmob.png");
    public static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(("shape-shifter-curse"), "animations/test_tmob.json");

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
