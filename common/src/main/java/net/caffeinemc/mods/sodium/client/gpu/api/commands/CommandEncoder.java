package net.caffeinemc.mods.sodium.client.gpu.api.commands;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBufferSlice;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public interface CommandEncoder {
    RenderPass createRenderPass(Supplier<String> label);

    RenderPass createRenderPass(Supplier<String> label, RenderTargetBinding target);

    void writeToBuffer(GpuBufferSlice destination, ByteBuffer data);

    void copyToBuffer(GpuBufferSlice source, GpuBufferSlice target);

    GpuFence createFence();

    void submit();
}
