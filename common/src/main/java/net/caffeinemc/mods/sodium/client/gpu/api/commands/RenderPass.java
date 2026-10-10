package net.caffeinemc.mods.sodium.client.gpu.api.commands;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBufferSlice;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.IndexType;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public interface RenderPass extends AutoCloseable {
    void setPipeline(CompiledRenderPipeline pipeline);

    void setUniform(String name, @Nullable GpuTextureView textureView, @Nullable GpuSampler sampler);

    void setUniform(String name, GpuBuffer value);

    void setUniform(String name, GpuBufferSlice value);

    void pushConstants(ByteBuffer value);

    void enableScissor(int x, int y, int width, int height);

    void disableScissor();

    void setVertexBuffer(int slot, @Nullable GpuBufferSlice vertexBuffer);

    void setIndexBuffer(GpuBuffer indexBuffer, IndexType indexType);

    void draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance);

    void drawIndexed(int indexCount, int instanceCount, int firstIndex, int vertexOffset, int firstInstance);

    void multiDraw(IntBuffer firstVertices, IntBuffer vertexCounts, int drawCount);

    void multiDrawIndexed(PointerBuffer firstIndexOffsets, IntBuffer indexCounts, IntBuffer vertexOffsets, int drawCount);

    @Override
    void close();
}
