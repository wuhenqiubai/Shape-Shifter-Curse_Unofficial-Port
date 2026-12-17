package net.onixary.shapeShifterCurseFabric.form_giving_custom_entity.deer;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@SuppressWarnings("removal")
public class TransformativeDeerEntityRenderer extends GeoEntityRenderer<TransformativeDeerEntity> {
    private static final ResourceLocation EMISSION = ResourceLocation.fromNamespaceAndPath("shape-shifter-curse", "textures/entity/mob/sika_deer_spirit_emission.png");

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
