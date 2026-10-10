package net.caffeinemc.mods.sodium.client.gpu.api.device;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.CommandEncoder;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.SamplerCache;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public interface GpuDevice {
    GpuBuffer createBuffer(Supplier<String> label, int usage, long size);

    GpuBuffer createBuffer(Supplier<String> label, int usage, ByteBuffer data);

    CommandEncoder createCommandEncoder();

    CompiledRenderPipeline precompilePipeline(RenderPipeline pipeline);

    void clearPipelineCache();

    SamplerCache getSamplerCache();

    DeviceInfo getDeviceInfo();

    GpuBackend getBackend();

    String getBackendName();
}
