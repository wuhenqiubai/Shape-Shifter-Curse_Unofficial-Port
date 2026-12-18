package net.onixary.shapeShifterCurseFabric.screen_effect;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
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
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.onixary.shapeShifterCurseFabric.ShapeShifterCurseFabric;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public final class WorldDepthPulse {
    private static final Identifier DEPTH_SCAN_ID = ShapeShifterCurseFabric.identifier("depth_scan");
    private static final Map<Identifier, Boolean> shaders = new HashMap<>(Map.of(DEPTH_SCAN_ID, true));
    private static final BindGroupLayout SCAN_BIND_GROUP = BindGroupLayout.builder()
            .withUniform("DepthScanUniforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();
    private static final RenderPipeline SCAN_PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(ShapeShifterCurseFabric.identifier("pipeline/depth_scan"))
            .withVertexShader(ShapeShifterCurseFabric.identifier("core/world_depth_pulse"))
            .withFragmentShader(ShapeShifterCurseFabric.identifier("core/depth_scan"))
            .withBindGroupLayout(SCAN_BIND_GROUP)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build());
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putMat4f().putVec4().get();

    private record ScanUniforms(Matrix4f invViewProjection, float originX, float originY, float originZ, float radius) implements DynamicGpuDataStorage.DynamicGpuData {
        @Override
        public void write(ByteBuffer buffer) {
            Std140Builder.intoBuffer(buffer)
                    .putMat4f(invViewProjection)
                    .putVec4(originX, originY, originZ, radius);
        }
    }

    private static DynamicGpuDataStorage<ScanUniforms> uniformStorage;
    private static final Matrix4f inverseViewProjection = new Matrix4f();
    private static RenderTarget depth;
    private static boolean captured;
    private static Pulse pulse;

    private record Pulse(ClientLevel world, Vec3 origin, Identifier shader, long start, int ticks, float range) {}

    public static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pulse = null;
            captured = false;
            if (depth != null) depth.destroyBuffers();
            depth = null;
        });
    }

    public static void start(Entity owner, Identifier shader, int ticks, float range) {
        if (owner == Minecraft.getInstance().player) startAt(owner.position(), shader, ticks, range);
    }

    public static void startAt(Vec3 origin, Identifier shader, int ticks, float range) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !shaders.containsKey(shader) || ticks <= 0 || range <= 0) return;
        pulse = new Pulse(client.level, origin, shader, client.level.getGameTime(), ticks, range);
    }

    public static void onWorldRenderStart(ClientLevel world, Matrix4f view, Matrix4f projection) {
        captured = false;
        if (pulse == null) return;
        if (pulse.world != world || world.getGameTime() - pulse.start >= pulse.ticks) {
            pulse = null;
            return;
        }
        inverseViewProjection.set(projection).mul(view).invert();
    }

    public static void captureWorldDepth() {
        if (pulse == null) return;
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (depth == null) {
            depth = new TextureTarget("SSC depth pulse", main.width, main.height, null, GpuFormat.D32_FLOAT);
        } else if (depth.width != main.width || depth.height != main.height) {
            depth.resize(main.width, main.height);
        }
        depth.copyDepthFrom(main);
        captured = true;
    }

    public static void render(float delta) {
        if (!captured || pulse == null) return;
        captured = false;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        Vec3 origin = pulse.origin.subtract(client.gameRenderer.mainCamera().position());
        float radius = pulse.range * ((client.level.getGameTime() - pulse.start) + delta) / pulse.ticks;

        if (uniformStorage == null) {
            uniformStorage = new DynamicGpuDataStorageMapped<>("SSC depth scan uniform", UNIFORM_SIZE, GpuBuffer.USAGE_UNIFORM, 2);
        }
        GpuBufferSlice slice = uniformStorage.writeData(new ScanUniforms(
                new Matrix4f(inverseViewProjection), (float) origin.x, (float) origin.y, (float) origin.z, radius));

        RenderTarget main = client.gameRenderer.mainRenderTarget();
        try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "SSC depth scan", main.getColorTextureView(), Optional.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(SCAN_PIPELINE));
            renderPass.setUniform("DepthScanUniforms", slice);
            renderPass.setUniform("Sampler0", depth.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.draw(3, 1, 0, 0);
        }
        uniformStorage.endFrame();
    }
}
