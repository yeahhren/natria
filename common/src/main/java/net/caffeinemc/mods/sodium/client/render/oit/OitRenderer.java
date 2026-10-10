package net.caffeinemc.mods.sodium.client.render.oit;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;
import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.CommandEncoder;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BindGroupLayout;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BlendFunction;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.ColorTargetState;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.PrimitiveTopology;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.UniformType;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.FilterMode;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.client.gpu.backend.gl.GlDevice;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.resource.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.Optional;

// NB: OIT is really slow
//     Please don't use it
//     It's only here because I thought I'd have some fun ;)
public class OitRenderer {
    private static final VertexFormat FULLSCREEN_FORMAT = VertexFormat.builder(0)
            .addAttribute("a_Position", GpuFormat.RG32_FLOAT)
            .build();

    private static final RenderPipeline COMPOSITE = RenderPipeline.builder()
            .withLocation(new Identifier("sodium", "pipeline/oit_composite"))
            .withVertexShader(new Identifier("sodium", "oit/composite"))
            .withFragmentShader(new Identifier("sodium", "oit/composite"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("Accumulation", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("Transmittance", UniformType.COMBINED_IMAGE_SAMPLER)
                    .build())
            .withCull(false)
            .withDepthStencilState(null)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withVertexBinding(0, FULLSCREEN_FORMAT)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.PREMULTIPLIED), GpuFormat.RGBA8_UNORM, 15))
            .build();

    @Nullable
    private static OitTargets targets;
    @Nullable
    private static GpuBuffer fullscreenTriangle;

    public static boolean isEnabled() {
        if (!SodiumClientMod.options().quality.improvedTransparency || !GLX.useFbo()) {
            return false;
        }

        var info = RenderSystem.getDevice().getDeviceInfo();

        return info.features().floatRenderTargets() && info.features().multipleRenderTargets() &&
                info.limits().maxDrawBuffers() >= OitSettings.transmittanceTargetCount() &&
                Minecraft.getInstance().getRenderTarget().useDepth;
    }

    public static void render(SodiumWorldRenderer renderer, ChunkRenderMatrices matrices, double x, double y, double z, FogParameters fogParameters, GpuSampler terrainSampler) {
        OitTargets targets = prepareTargets(Minecraft.getInstance().getRenderTarget());
        targets.clear();

        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        for (OitStage stage : OitStage.values()) {
            try (RenderPass pass = encoder.createRenderPass(() -> "OIT " + stage, targets.getTarget(stage))) {
                if (stage != OitStage.DEPTH_BOUNDS) {
                    pass.setUniform("DepthBoundsSampler", targets.getDepthBoundsView(), nearest);
                }

                if (stage == OitStage.ACCUMULATE) {
                    for (int i = 0; i < targets.getCoefficientTargetCount(); i++) {
                        pass.setUniform("Coeff" + i, targets.getCoefficientView(i), nearest);
                    }
                }

                renderer.renderLayer(matrices, DefaultTerrainRenderPasses.TRANSLUCENT, x, y, z, fogParameters, terrainSampler, pass, stage);
            }
        }

        try (RenderPass pass = encoder.createRenderPass(() -> "OIT Composite")) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(COMPOSITE));
            pass.setUniform("Accumulation", targets.getAccumulateView(), nearest);
            pass.setUniform("Transmittance", targets.getCoefficientView(targets.getCoefficientTargetCount() - 1), nearest);
            pass.setVertexBuffer(0, getFullscreenTriangle().slice());
            pass.draw(3, 1, 0, 0);
        }
    }

    private static OitTargets prepareTargets(RenderTarget main) {
        int coefficientTargets = OitSettings.transmittanceTargetCount();

        if (targets == null || !targets.matches(main.width, main.height, main.depthBufferId, coefficientTargets)) {
            if (targets != null) {
                targets.delete();
            }

            targets = new OitTargets(((GlDevice) RenderSystem.getDevice()).caps(), main.width, main.height, main.depthBufferId, coefficientTargets);
        }

        return targets;
    }

    private static GpuBuffer getFullscreenTriangle() {
        if (fullscreenTriangle == null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = stack.malloc(3 * 8);
                data.putFloat(-1.0f).putFloat(-1.0f)
                        .putFloat(3.0f).putFloat(-1.0f)
                        .putFloat(-1.0f).putFloat(3.0f)
                        .flip();

                fullscreenTriangle = RenderSystem.getDevice().createBuffer(() -> "OIT fullscreen triangle", GpuBuffer.USAGE_VERTEX, data);
            }
        }

        return fullscreenTriangle;
    }

    public static void destroy() {
        if (targets != null) {
            targets.delete();
            targets = null;
        }

        if (fullscreenTriangle != null) {
            fullscreenTriangle.close();
            fullscreenTriangle = null;
        }
    }
}
