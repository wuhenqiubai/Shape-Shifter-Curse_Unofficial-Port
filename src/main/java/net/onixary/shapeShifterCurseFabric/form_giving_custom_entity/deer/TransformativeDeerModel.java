package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;

public class TransformativeDeerModel extends GeoModel<TransformativeDeerEntity> {
    public static final Identifier MODEL = Identifier.fromNamespaceAndPath("shape-shifter-curse", "geo/entity/test_tmob.geo.json");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("shape-shifter-curse", "textures/entity/mob/test_tmob.png");
    public static final Identifier ANIMATION = Identifier.fromNamespaceAndPath("shape-shifter-curse", "animations/test_tmob.json");

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return MODEL;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return TEXTURE;
    }

    @Override
    public Identifier getAnimationResource(TransformativeDeerEntity animatable) {
        return ANIMATION;
    }
}