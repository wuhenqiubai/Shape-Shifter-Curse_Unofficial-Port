package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class TransformativeDeerEntityRenderer extends GeoEntityRenderer<TransformativeDeerEntity, TransformativeDeerRenderState> {
    private static final Identifier EMISSION = Identifier.fromNamespaceAndPath("shape-shifter-curse", "textures/entity/mob/sika_deer_spirit_emission.png");

    public TransformativeDeerEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new TransformativeDeerModel());
        withRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            protected RenderType getRenderType(TransformativeDeerRenderState renderState) {
                return RenderTypes.entityCutout(EMISSION, false);
            }
        });
    }

    @Override
    public TransformativeDeerRenderState createRenderState(TransformativeDeerEntity animatable, Void relatedObject) {
        return new TransformativeDeerRenderState();
    }
}