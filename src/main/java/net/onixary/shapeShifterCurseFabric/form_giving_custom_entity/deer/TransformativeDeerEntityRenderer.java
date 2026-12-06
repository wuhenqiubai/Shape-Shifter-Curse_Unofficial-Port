package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class TransformativeDeerEntityRenderer extends GeoEntityRenderer<TransformativeDeerEntity> {
    public TransformativeDeerEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new TransformativeDeerModel());
    }
}
