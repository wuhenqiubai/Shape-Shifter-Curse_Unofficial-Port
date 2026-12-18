package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.mixin.accessor.RenderTypeAccessor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

import static net.onixary.shapeShifterCurseFabric.additional_power.EntityMarkerAction.MAX_SLOT;

public final class EntityMarkers {
    private static final BindGroupLayout ID_BIND_GROUP = BindGroupLayout.builder()
            .withUniform("MarkerUniforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();
    private static final BindGroupLayout OVERLAY_BIND_GROUP = BindGroupLayout.builder()
            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("Sampler1", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();
    private static final RenderPipeline ID_PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(ShapeShifterCurseFabric.identifier("pipeline/entity_marker_id"))
            .withVertexShader(ShapeShifterCurseFabric.identifier("core/entity_marker_id"))
            .withFragmentShader(ShapeShifterCurseFabric.identifier("core/entity_marker_id"))
            .withBindGroupLayout(ID_BIND_GROUP)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withCull(false)
            .build());
    private static final RenderPipeline OVERLAY_PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(ShapeShifterCurseFabric.identifier("pipeline/entity_marker_overlay"))
            .withVertexShader(ShapeShifterCurseFabric.identifier("core/world_depth_pulse"))
            .withFragmentShader(ShapeShifterCurseFabric.identifier("core/entity_marker_overlay"))
            .withBindGroupLayout(OVERLAY_BIND_GROUP)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .build());
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().get();

    private record MarkerUniforms(Matrix4f worldVP) implements DynamicGpuDataStorage.DynamicGpuData {
        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer).putMat4f(worldVP);
        }
    }

    private static DynamicGpuDataStorage<MarkerUniforms> uniformStorage;
    private static final EntityMarkerPalette palette = new EntityMarkerPalette();
    private static final EntityMarkerState markers = new EntityMarkerState();
    private static ClientLevel world;
    private static final Matrix4f vp = new Matrix4f();
    private static Frustum frustum;
    private static RenderTarget mask;
    private static StagedVertexBuffer staged;
    private static final Map<PreparedRenderType.Texture, StagedVertexBuffer.Draw> draws = new LinkedHashMap<>();
    private static final Map<RenderType, Optional<PreparedRenderType.Texture>> textureCache = new HashMap<>();

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(palette);
        ClientTickEvents.END_LEVEL_TICK.register(current -> {
            if (current == world && markers.active()) markers.tick();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            reset();
            if (mask != null) mask.destroyBuffers();
            mask = null;
            if (staged != null) staged.close();
            staged = null;
            draws.clear();
            textureCache.clear();
        });
    }

    public static void onWorldRenderStart(ClientLevel current, Matrix4f view, Matrix4f projection) {
        if (world != null && world != current) reset();
        if (!markers.active()) return;
        vp.set(projection).mul(view);
        frustum = new Frustum(view, projection);
        Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
        frustum.prepare(eye.x, eye.y, eye.z);
    }

    private static void reset() {
        markers.clear();
        world = null;
        frustum = null;
    }

    public static void show(ClientLevel current, int slot, int ticks) {
        if (current == null || slot < 1 || slot > MAX_SLOT || ticks <= 0) return;
        if (current != world) reset();
        world = current;
        markers.show(slot, ticks);
    }

    public static void showTarget(ClientLevel current, UUID target, int mask, int ticks) {
        if (current == null || mask <= 0 || mask >= (1 << MAX_SLOT) || ticks <= 0) return;
        if (current != world) reset();
        world = current;
        markers.showTarget(target, mask, ticks);
    }

    public static void render(float delta) {
        if (!markers.active() || frustum == null) return;
        var client = Minecraft.getInstance();
        var eye = client.gameRenderer.mainCamera().position();
        var dispatcher = client.getEntityRenderDispatcher();
        for (Entity e : world.entitiesForRendering()) {
            int matches = markers.matches(e.getUUID(), palette.slots(e.getType()));
            if (matches == 0 || (e == client.getCameraEntity() && client.options.getCameraType().isFirstPerson())) continue;
            if (!dispatcher.shouldRender(e, frustum, eye.x, eye.y, eye.z, delta)) continue;
            collect(client, e, eye, delta, Integer.numberOfTrailingZeros(matches) + 1);
        }
        if (!draws.isEmpty()) draw(client);
        frustum = null;
    }

    private static void collect(Minecraft client, Entity e, Vec3 eye, float delta, int slot) {
        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.extractEntity(e, delta);
        Vec3 pos = e.getPosition(delta).subtract(eye);
        PoseStack matrices = new PoseStack();
        CameraRenderState cameraState = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        MarkerCollector collector = new MarkerCollector(slot);
        dispatcher.submit(state, cameraState, pos.x, pos.y, pos.z, matrices, collector);
    }

    private static void draw(Minecraft client) {
        RenderTarget main = client.gameRenderer.mainRenderTarget();
        try {
            if (mask == null) mask = new TextureTarget("SSC entity markers", main.width, main.height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
            else if (mask.width != main.width || mask.height != main.height) mask.resize(main.width, main.height);
            if (uniformStorage == null) {
                uniformStorage = new DynamicGpuDataStorageMapped<>("SSC entity marker uniform", UNIFORM_SIZE, GpuBuffer.USAGE_UNIFORM, 2);
            }
            GpuBufferSlice slice = uniformStorage.writeData(new MarkerUniforms(new Matrix4f(vp)));
            staged.upload();
            try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "SSC entity marker ids", mask.getColorTextureView(), Optional.of(new Vector4f(0f, 0f, 0f, 0f)), mask.getDepthTextureView(), OptionalDouble.of(0.0))) {
                renderPass.setPipeline(RenderSystem.getCompiledPipeline(ID_PIPELINE));
                renderPass.setUniform("MarkerUniforms", slice);
                for (Map.Entry<PreparedRenderType.Texture, StagedVertexBuffer.Draw> entry : draws.entrySet()) {
                    staged.requestIndexCount(entry.getValue());
                    StagedVertexBuffer.ExecuteInfo info = staged.getExecuteInfo(entry.getValue());
                    if (info == null) continue;
                    renderPass.setUniform("Sampler0", entry.getKey().textureView(), entry.getKey().sampler());
                    renderPass.setVertexBuffer(0, info.vertexBuffer().slice());
                    renderPass.setIndexBuffer(info.indexBuffer(), info.indexType());
                    renderPass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
                }
            }
            try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "SSC entity marker overlay", main.getColorTextureView(), Optional.empty())) {
                renderPass.setPipeline(RenderSystem.getCompiledPipeline(OVERLAY_PIPELINE));
                renderPass.setUniform("Sampler0", mask.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                renderPass.setUniform("Sampler1", palette.textureView(), palette.sampler());
                renderPass.draw(3, 1, 0, 0);
            }
            uniformStorage.endFrame();
        } finally {
            draws.clear();
            if (staged != null) staged.endFrame();
        }
    }

    private static PreparedRenderType.@Nullable Texture markerTexture(RenderType renderType) {
        if (renderType == null || renderType.primitiveTopology() != PrimitiveTopology.QUADS) return null;
        return textureCache.computeIfAbsent(renderType, type -> {
            Minecraft client = Minecraft.getInstance();
            RenderSetup setup = ((RenderTypeAccessor) (Object) type).ssc$getState();
            List<PreparedRenderType.Texture> textures = setup.prepareTextures(client.getTextureManager(), RenderSystem.getSamplerCache(),
                    client.gameRenderer.overlayTexture().getTextureView(), client.gameRenderer.lightmap());
            for (PreparedRenderType.Texture texture : textures) {
                if ("Sampler0".equals(texture.name())) return Optional.of(texture);
            }
            return Optional.empty();
        }).orElse(null);
    }

    private static IdVertexConsumer idConsumer(RenderType renderType, int slot) {
        PreparedRenderType.Texture texture = markerTexture(renderType);
        if (texture == null) return null;
        if (staged == null) staged = new StagedVertexBuffer(() -> "SSC entity markers", 4096);
        StagedVertexBuffer.Draw draw = draws.computeIfAbsent(texture, key -> staged.appendDraw(DefaultVertexFormat.POSITION_TEX_COLOR, PrimitiveTopology.QUADS));
        return new IdVertexConsumer(staged.getVertexBuilder(draw), slot);
    }

    private static final class MarkerCollector implements SubmitNodeCollector {
        private final int slot;

        private MarkerCollector(int slot) {
            this.slot = slot;
        }

        @Override
        public OrderedSubmitNodeCollector order(int i) {
            return this;
        }

        @Override
        public <S> void submitModel(Model<? super S> model, S object, PoseStack poseStack, RenderType renderType, int light, int overlay, int color, @Nullable UvMapping uvMapping, int outlineColor) {
            IdVertexConsumer consumer = idConsumer(renderType, this.slot);
            if (consumer == null) return;
            PoseStack local = new PoseStack();
            local.last().set(poseStack.last());
            model.setupAnim(object);
            model.renderToBuffer(local, consumer, light, overlay, color);
        }

        @Override
        public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay, int color, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {}

        @Override
        public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer) {
            IdVertexConsumer consumer = idConsumer(renderType, this.slot);
            if (consumer == null) return;
            customGeometryRenderer.render(poseStack.last().copy(), consumer);
        }

        @Override public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {}
        @Override public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords, CameraRenderState camera) {}
        @Override public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor, int outlineColor) {}
        @Override public void submitTextBackground(PoseStack poseStack, float x0, float y0, float x1, float y1, int color, Font.DisplayMode displayMode, int lightCoords) {}
        @Override public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {}
        @Override public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {}
        @Override public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState, int outlineColor) {}
        @Override public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords, int overlayCoords, int outlineColor) {}
        @Override public void submitBreakingBlockModel(PoseStack poseStack, List<BlockStateModelPart> parts, int progress, boolean isBlockTranslucent) {}
        @Override public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {}
        @Override public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers, ItemQuads quads, ItemStackRenderState.FoilType foilType) {}
        @Override public void submitQuadParticleGroup(QuadParticleRenderState particles) {}
        @Override public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {}
    }

    private static final class IdVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final int slot;

        private IdVertexConsumer(VertexConsumer delegate, int slot) {
            this.delegate = delegate;
            this.slot = slot;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { this.delegate.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { this.delegate.setColor(this.slot, 0, 0, 255); return this; }
        @Override public VertexConsumer setColor(int color) { this.delegate.setColor(this.slot, 0, 0, 255); return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.delegate.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
