package net.caffeinemc.mods.sodium.client.gpu;

import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuDevice;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.SamplerCache;
import net.caffeinemc.mods.sodium.client.gpu.backend.gl.GlDevice;
import org.jspecify.annotations.Nullable;

public class RenderSystem {
    @Nullable
    private static GpuDevice device;
    @Nullable
    private static Thread renderThread;

    public static void initialize() {
        if (device != null) {
            throw new IllegalStateException("Render device has already been initialized");
        }

        renderThread = Thread.currentThread();
        device = GlDevice.create();
    }

    public static boolean isInitialized() {
        return device != null;
    }

    public static GpuDevice getDevice() {
        GpuDevice device = RenderSystem.device;

        if (device == null) {
            throw new IllegalStateException("Render device has not been initialized");
        }

        return device;
    }

    public static CompiledRenderPipeline getCompiledPipeline(RenderPipeline pipeline) {
        return getDevice().precompilePipeline(pipeline);
    }

    public static SamplerCache getSamplerCache() {
        return getDevice().getSamplerCache();
    }

    public static boolean isOnRenderThread() {
        return Thread.currentThread() == renderThread;
    }

    public static void assertOnRenderThread() {
        if (!isOnRenderThread()) {
            throw new IllegalStateException("Rendercall from wrong thread: " + Thread.currentThread().getName());
        }
    }
}
