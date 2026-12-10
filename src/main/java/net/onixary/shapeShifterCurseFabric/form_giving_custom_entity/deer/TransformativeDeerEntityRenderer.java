package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class TransformativeDeerEntityRenderer extends GeoEntityRenderer<TransformativeDeerEntity, EntityRenderState> {
    public TransformativeDeerEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new TransformativeDeerModel());
    }
}