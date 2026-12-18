package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import net.onixary.shapeShifterCurseFabric.mixin.accessor.RenderTypeAccessor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.UUID;

import static net.onixary.shapeShifterCurseFabric.additional_power.EntityMarkerAction.MAX_SLOT;

public final class EntityMarkers {
    private static final RenderPipeline ID_PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(ShapeShifterCurseFabric.identifier("pipeline/entity_marker_id"))
            .withVertexShader(ShapeShifterCurseFabric.identifier("core/entity_marker_id"))
            .withFragmentShader(ShapeShifterCurseFabric.identifier("core/entity_marker_id"))
            .withSampler("Sampler0")
            .withUniform("MarkerUniforms", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true))
            .withCull(false)
            .build());
    private static final RenderPipeline OVERLAY_PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(ShapeShifterCurseFabric.identifier("pipeline/entity_marker_overlay"))
            .withVertexShader(ShapeShifterCurseFabric.identifier("core/world_depth_pulse"))
            .withFragmentShader(ShapeShifterCurseFabric.identifier("core/entity_marker_overlay"))
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .build());
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().get();

    private record MarkerUniforms(Matrix4f worldVP) implements DynamicUniformStorage.DynamicUniform {
        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer).putMat4f(worldVP);
        }
    }

    private static DynamicUniformStorage<MarkerUniforms> uniformStorage;
    private static final EntityMarkerPalette palette = new EntityMarkerPalette();
    private static final EntityMarkerState markers = new EntityMarkerState();
    private static ClientLevel world;
    private static final Matrix4f vp = new Matrix4f();
    private static Frustum frustum;
    private static RenderTarget mask;
    private record Batch(ByteBufferBuilder memory, BufferBuilder builder) {}
    private static final Map<RenderSetup.TextureAndSampler, Batch> batches = new LinkedHashMap<>();
    private static final ArrayList<ByteBufferBuilder> pool = new ArrayList<>();

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(palette);
        ClientTickEvents.END_LEVEL_TICK.register(current -> {
            if (current == world && markers.active()) markers.tick();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            reset();
            if (mask != null) mask.destroyBuffers();
            mask = null;
            pool.forEach(ByteBufferBuilder::close);
            pool.clear();
        });
    }

    public static void onWorldRenderStart(ClientLevel current, Matrix4f view, Matrix4f projection) {
        if (world != null && world != current) reset();
        if (!markers.active()) return;
        vp.set(projection).mul(view);
        frustum = new Frustum(view, projection);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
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
        var eye = client.gameRenderer.getMainCamera().position();
        var dispatcher = client.getEntityRenderDispatcher();
        for (Entity e : world.entitiesForRendering()) {
            int matches = markers.matches(e.getUUID(), palette.slots(e.getType()));
            if (matches == 0 || (e == client.getCameraEntity() && client.options.getCameraType().isFirstPerson())) continue;
            if (!dispatcher.shouldRender(e, frustum, eye.x, eye.y, eye.z)) continue;
            collect(client, e, eye, delta, Integer.numberOfTrailingZeros(matches) + 1);
        }
        if (!batches.isEmpty()) draw(client);
        frustum = null;
    }

    private static void collect(Minecraft client, Entity e, Vec3 eye, float delta, int slot) {
        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.extractEntity(e, delta);
        Vec3 pos = e.getPosition(delta).subtract(eye);
        PoseStack matrices = new PoseStack();
        CameraRenderState cameraState = client.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        MarkerCollector collector = new MarkerCollector(slot);
        dispatcher.submit(state, cameraState, pos.x, pos.y, pos.z, matrices, collector);
    }

    private static void draw(Minecraft client) {
        RenderTarget main = client.getMainRenderTarget();
        try {
            if (mask == null) mask = new TextureTarget("SSC entity markers", main.width, main.height, true);
            else if (mask.width != main.width || mask.height != main.height) mask.resize(main.width, main.height);
            if (uniformStorage == null) {
                uniformStorage = new DynamicUniformStorage<>("SSC entity marker uniform", UNIFORM_SIZE, 2);
            }
            GpuBufferSlice slice = uniformStorage.writeUniform(new MarkerUniforms(new Matrix4f(vp)));
            try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "SSC entity marker ids", mask.getColorTextureView(), OptionalInt.of(0), mask.getDepthTextureView(), OptionalDouble.of(1.0))) {
                renderPass.setPipeline(ID_PIPELINE);
                renderPass.setUniform("MarkerUniforms", slice);
                for (Map.Entry<RenderSetup.TextureAndSampler, Batch> entry : batches.entrySet()) {
                    try (MeshData data = entry.getValue().builder().build()) {
                        if (data == null) continue;
                        GpuBuffer vertexBuffer = ID_PIPELINE.getVertexFormat().uploadImmediateVertexBuffer(data.vertexBuffer());
                        RenderSystem.AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(data.drawState().mode());
                        int indexCount = data.drawState().indexCount();
                        renderPass.bindTexture("Sampler0", entry.getKey().textureView(), entry.getKey().sampler());
                        renderPass.setVertexBuffer(0, vertexBuffer);
                        renderPass.setIndexBuffer(indexBuffer.getBuffer(indexCount), indexBuffer.type());
                        renderPass.drawIndexed(0, 0, indexCount, 1);
                    }
                }
            }
            try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "SSC entity marker overlay", main.getColorTextureView(), OptionalInt.empty())) {
                renderPass.setPipeline(OVERLAY_PIPELINE);
                renderPass.bindTexture("Sampler0", mask.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                renderPass.bindTexture("Sampler1", palette.textureView(), palette.sampler());
                renderPass.draw(0, 3);
            }
            uniformStorage.endFrame();
        } finally {
            batches.clear();
        }
    }

    private static RenderSetup.@Nullable TextureAndSampler markerTexture(RenderType renderType) {
        if (renderType == null || renderType.mode() != VertexFormat.Mode.QUADS) return null;
        RenderSetup setup = ((RenderTypeAccessor) (Object) renderType).ssc$getState();
        return setup.getTextures().get("Sampler0");
    }

    private static IdVertexConsumer idConsumer(RenderType renderType, int slot) {
        RenderSetup.TextureAndSampler texture = markerTexture(renderType);
        if (texture == null) return null;
        Batch batch = batches.computeIfAbsent(texture, key -> {
            int index = batches.size();
            ByteBufferBuilder memory;
            if (index == pool.size()) {
                memory = new ByteBufferBuilder(4096);
                pool.add(memory);
            } else {
                memory = pool.get(index);
            }
            return new Batch(memory, new BufferBuilder(memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR));
        });
        return new IdVertexConsumer(batch.builder(), slot);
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
        public <S> void submitModel(Model<? super S> model, S object, PoseStack poseStack, RenderType renderType, int light, int overlay, int color, @Nullable TextureAtlasSprite sprite, int outlineColor, ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
            IdVertexConsumer consumer = idConsumer(renderType, this.slot);
            if (consumer == null) return;
            PoseStack local = new PoseStack();
            local.last().set(poseStack.last());
            model.setupAnim(object);
            model.renderToBuffer(local, consumer, light, overlay, color);
        }

        @Override
        public void submitModelPart(ModelPart modelPart, PoseStack poseStack, RenderType renderType, int light, int overlay, @Nullable TextureAtlasSprite sprite, boolean bl, boolean bl2, int color, ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay, int outlineColor) {
            IdVertexConsumer consumer = idConsumer(renderType, this.slot);
            if (consumer == null) return;
            modelPart.render(poseStack, consumer, light, overlay, color);
        }

        @Override
        public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer) {
            IdVertexConsumer consumer = idConsumer(renderType, this.slot);
            if (consumer == null) return;
            customGeometryRenderer.render(poseStack.last().copy(), consumer);
        }

        @Override public void submitShadow(PoseStack poseStack, float f, List<EntityRenderState.ShadowPiece> list) {}
        @Override public void submitNameTag(PoseStack poseStack, @Nullable Vec3 vec3, int i, Component component, boolean bl, int j, double d, CameraRenderState cameraRenderState) {}
        @Override public void submitText(PoseStack poseStack, float f, float g, FormattedCharSequence formattedCharSequence, boolean bl, Font.DisplayMode displayMode, int i, int j, int k, int l) {}
        @Override public void submitFlame(PoseStack poseStack, EntityRenderState entityRenderState, Quaternionf quaternionf) {}
        @Override public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {}
        @Override public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState) {}
        @Override public void submitBreakingBlockModel(PoseStack poseStack, BlockStateModel blockStateModel, long seed, int progress) {}

        @Override public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords, int overlayCoords, int outlineColor) {}
        @Override public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers, List<BakedQuad> quads, ItemStackRenderState.FoilType foilType) {}
        @Override public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particleGroupRenderer) {}
    }

    private static final class IdVertexConsumer implements VertexConsumer {
        private final BufferBuilder builder;
        private final int slot;

        private IdVertexConsumer(BufferBuilder builder, int slot) {
            this.builder = builder;
            this.slot = slot;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { this.builder.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { this.builder.setColor(this.slot, 0, 0, 255); return this; }
        @Override public VertexConsumer setColor(int color) { this.builder.setColor(this.slot, 0, 0, 255); return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.builder.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
