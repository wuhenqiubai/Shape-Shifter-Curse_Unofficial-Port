package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;
import com.geckolib.renderer.base.GeoRenderState;

public class TransformativeDeerModel extends GeoModel<TransformativeDeerEntity> {
    public static final Identifier MODEL = Identifier.fromNamespaceAndPath("shape-shifter-curse", "geo/entity/sika_deer_spirit");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("shape-shifter-curse", "textures/entity/mob/sika_deer_spirit.png");
    public static final Identifier ANIMATION = Identifier.fromNamespaceAndPath("shape-shifter-curse", "sika_deer_spirit");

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
