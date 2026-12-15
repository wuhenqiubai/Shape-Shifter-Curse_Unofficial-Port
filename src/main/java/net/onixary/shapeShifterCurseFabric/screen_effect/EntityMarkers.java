package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.ShaderInstance;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.packs.PackType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static net.onixary.shapeShifterCurseFabric.additional_power.EntityMarkerAction.MAX_SLOT;
import net.minecraft.client.renderer.culling.Frustum;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeRenderType;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.OutlineBufferSource.EntityOutlineGenerator;
import net.minecraft.client.renderer.LightTexture;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Render model IDs against a private depth buffer: marked models occlude each other, terrain never does. */
public final class EntityMarkers {
    private static final EntityMarkerPalette palette = new EntityMarkerPalette();
    private static final EntityMarkerState markers = new EntityMarkerState();
    private static ClientLevel world;
    private static final Matrix4f vp = new Matrix4f();
    private static Frustum frustum;
    private static ShaderInstance ids, overlay;
    private static RenderTarget mask;
    private record Batch(ByteBufferBuilder memory, BufferBuilder builder) {}
    private static final Map<ResourceLocation, Batch> batches = new LinkedHashMap<>();
    private static final ArrayList<ByteBufferBuilder> pool = new ArrayList<>();

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(palette);
        CoreShaderRegistrationCallback.EVENT.register(ctx -> {
            ctx.register(ShapeShifterCurseFabric.identifier("entity_marker_id"), DefaultVertexFormat.POSITION_TEX_COLOR, p -> ids = p);
            ctx.register(ShapeShifterCurseFabric.identifier("entity_marker_overlay"), DefaultVertexFormat.POSITION, p -> overlay = p);
        });
        ClientTickEvents.END_WORLD_TICK.register(current -> {
            if (current == world && markers.active()) markers.tick();
        });
        WorldRenderEvents.START.register(ctx -> {
            if (world != null && world != ctx.world()) reset();
            if (!markers.active()) return;
            var view = ctx.matrixStack().last().pose();
            vp.set(ctx.projectionMatrix()).mul(view);
            frustum = new Frustum(view, ctx.projectionMatrix());
            var eye = ctx.camera().getPosition();
            frustum.prepare(eye.x, eye.y, eye.z);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            reset();
            if (mask != null) mask.destroyBuffers();
            mask = null;
            pool.forEach(ByteBufferBuilder::close);
            pool.clear();
        });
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
        var eye = client.gameRenderer.getMainCamera().getPosition();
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
        var renderer = client.getEntityRenderDispatcher().getRenderer(e);
        var pos = e.getPosition(delta).subtract(eye).add(renderer.getRenderOffset(e, delta));
        PoseStack matrices = new PoseStack();
        matrices.translate(pos.x, pos.y, pos.z);
        renderer.render(e, Mth.lerp(delta, e.yRotO, e.getYRot()), delta, matrices, layer -> {
            // Like vanilla glowing, only model layers with an outline contribute; not labels, shadows or glint.
            if (!(layer instanceof CompositeRenderType model) || (!layer.isOutline() && layer.outline().isEmpty())
                    || layer.mode() != Mode.QUADS) return DiscardVertices.INSTANCE;
            var texture = model.state().textureState.cutoutTexture();
            if (texture.isEmpty()) return DiscardVertices.INSTANCE;
            var buffer = batches.computeIfAbsent(texture.get(), key -> {
                int index = batches.size();
                ByteBufferBuilder memory;
                if (index == pool.size()) {
                    memory = new ByteBufferBuilder(4096);
                    pool.add(memory);
                } else {
                    memory = pool.get(index);
                }
                return new Batch(memory, new BufferBuilder(memory, Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR));
            });
            return new EntityOutlineGenerator(buffer.builder(), slot, 0, 0, 255);
        }, LightTexture.FULL_BRIGHT);
    }

    private static void draw(Minecraft client) {
        RenderTarget main = client.getMainRenderTarget();
        ShaderInstance previous = RenderSystem.getShader();
        int texture0 = RenderSystem.getShaderTexture(0), texture1 = RenderSystem.getShaderTexture(1);
        try {
            if (mask == null) mask = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            else if (mask.width != main.width || mask.height != main.height)
                mask.resize(main.width, main.height, Minecraft.ON_OSX);
            RenderSystem.depthMask(true);
            mask.setClearColor(0, 0, 0, 0);
            mask.clear(Minecraft.ON_OSX);
            mask.bindWrite(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShader(() -> ids);
            ids.getUniform("WorldVP").set(vp);
            batches.forEach((texture, batch) -> {
                try (MeshData data = batch.builder().build()) {
                    if (data != null) {
                        RenderSystem.setShaderTexture(0, texture);
                        BufferUploader.drawWithShader(data);
                    }
                }
            });

            main.bindWrite(true);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> overlay);
            RenderSystem.setShaderTexture(0, mask.getColorTextureId());
            RenderSystem.setShaderTexture(1, palette.textureId());
            var b = Tesselator.getInstance().begin(Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            b.addVertex(-1, -1, 0); b.addVertex(3, -1, 0); b.addVertex(-1, 3, 0);
            BufferUploader.drawWithShader(b.buildOrThrow());
        } finally {
            batches.clear();
            main.bindWrite(true);
            RenderSystem.setShaderTexture(0, texture0);
            RenderSystem.setShaderTexture(1, texture1);
            RenderSystem.setShader(() -> previous);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private enum DiscardVertices implements VertexConsumer {
        INSTANCE;
        public VertexConsumer addVertex(float x,float y,float z) { return this; }
        public VertexConsumer setColor(int r,int g,int b,int a) { return this; }
        public VertexConsumer setUv(float u,float v) { return this; }
        public VertexConsumer setUv1(int u,int v) { return this; }
        public VertexConsumer setUv2(int u,int v) { return this; }
        public VertexConsumer setNormal(float x,float y,float z) { return this; }
    }
}
