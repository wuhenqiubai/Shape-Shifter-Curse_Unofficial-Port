package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.ShaderInstance;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.HashMap;
import java.util.Map;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.multiplayer.ClientPacketListener;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.blaze3d.vertex.BufferUploader;

/** A one-shot world-space pulse. Shaders share a depth snapshot, inverse view-projection,
 * camera-relative origin and growing radius; only the surface shading is effect-specific. */
public final class WorldDepthPulse {
    private static final Map<ResourceLocation, ShaderInstance> shaders = new HashMap<>();
    private static final Matrix4f inverseViewProjection = new Matrix4f();
    private static RenderTarget depth;
    private static boolean captured;
    private static Pulse pulse;

    private record Pulse(ClientLevel world, Vec3 origin, ResourceLocation shader, long start, int ticks, float range) {}

    public static void register() {
        CoreShaderRegistrationCallback.EVENT.register(ctx -> {
            ResourceLocation scan = ShapeShifterCurseFabric.identifier("depth_scan");
            ctx.register(scan, DefaultVertexFormat.POSITION, shader -> shaders.put(scan, shader));
        });
        WorldRenderEvents.START.register(ctx -> {
            captured = false;
            if (pulse == null) return;
            if (pulse.world != ctx.world() || ctx.world().getGameTime() - pulse.start >= pulse.ticks) {
                pulse = null;
                return;
            }
            inverseViewProjection.set(ctx.projectionMatrix()).mul(ctx.matrixStack().last().pose()).invert();
        });
        WorldRenderEvents.END.register(ctx -> {
            if (pulse != null) capture(Minecraft.getInstance().getMainRenderTarget());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pulse = null;
            captured = false;
            if (depth != null) depth.destroyBuffers();
            depth = null;
        });
    }

    public static void start(Entity owner, ResourceLocation shader, int ticks, float range) {
        if (owner == Minecraft.getInstance().player) startAt(owner.position(), shader, ticks, range);
    }

    public static void startAt(Vec3 origin, ResourceLocation shader, int ticks, float range) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !shaders.containsKey(shader) || ticks <= 0 || range <= 0) return;
        pulse = new Pulse(client.level, origin, shader, client.level.getGameTime(), ticks, range);
    }

    private static void capture(RenderTarget main) {
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            if (depth == null) {
                depth = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            } else if (depth.width != main.width || depth.height != main.height) {
                depth.resize(main.width, main.height, Minecraft.ON_OSX);
            }
            depth.copyDepthFrom(main);
            captured = true;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
        }
    }

    /** Called after GameRenderer.renderWorld, before the HUD. Never sample an attached draw texture. */
    public static void render(float delta) {
        if (!captured || pulse == null) return;
        captured = false;
        Minecraft client = Minecraft.getInstance();
        ShaderInstance shader = shaders.get(pulse.shader);
        Vec3 origin = pulse.origin.subtract(client.gameRenderer.getMainCamera().getPosition());
        shader.getUniform("InvViewProj").set(inverseViewProjection);
        shader.getUniform("Origin").set((float) origin.x, (float) origin.y, (float) origin.z);
        shader.getUniform("Radius").set(pulse.range * ((client.level.getGameTime() - pulse.start) + delta) / pulse.ticks);

        client.getMainRenderTarget().bindWrite(true);
        var previousShader = RenderSystem.getShader();
        int previousTexture = RenderSystem.getShaderTexture(0);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, depth.getDepthTextureId());
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            BufferBuilder b = Tesselator.getInstance().begin(Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            b.addVertex(-1, -1, 0);
            b.addVertex(3, -1, 0);
            b.addVertex(-1, 3, 0);
            BufferUploader.drawWithShader(b.buildOrThrow());
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0, previousTexture);
            RenderSystem.setShader(() -> previousShader);
        }
    }
}
