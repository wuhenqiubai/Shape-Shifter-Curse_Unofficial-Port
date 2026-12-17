package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

@SuppressWarnings("removal")
public class TransformativeDeerEntityRenderer extends GeoEntityRenderer<TransformativeDeerEntity> {
    private static final Identifier EMISSION = Identifier.fromNamespaceAndPath("shape-shifter-curse", "textures/entity/mob/sika_deer_spirit_emission.png");

    public TransformativeDeerEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new TransformativeDeerModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            protected RenderType getRenderType(TransformativeDeerEntity entity) {
                // GeckoLib supplies full light; the emissive shader would discard alpha 18/255.
                return RenderType.entityNoOutline(EMISSION);
            }
        });
    }
}
