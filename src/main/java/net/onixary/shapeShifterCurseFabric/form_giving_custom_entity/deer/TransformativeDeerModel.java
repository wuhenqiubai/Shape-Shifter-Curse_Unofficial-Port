package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.resources.Identifier;
import software.bernie.geckolib.model.GeoModel;

public class TransformativeDeerModel extends GeoModel<TransformativeDeerEntity> {
    public static final Identifier MODEL = Identifier.fromNamespaceAndPath("shape-shifter-curse", "geo/entity/sika_deer_spirit.geo.json");
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(("shape-shifter-curse"), "textures/entity/mob/sika_deer_spirit.png");
    public static final Identifier ANIMATION = Identifier.fromNamespaceAndPath(("shape-shifter-curse"), "animations/sika_deer_spirit.animation.json");

    @Override
    public Identifier getModelResource(TransformativeDeerEntity animatable) {
        return MODEL;
    }

    @Override
    public Identifier getTextureResource(TransformativeDeerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public Identifier getAnimationResource(TransformativeDeerEntity animatable) {
        return ANIMATION;
    }
}
