package net.caffeinemc.mods.sodium.client.render.chunk.vertex.format;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuBackend;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.LegacyChunkVertex;

public class ChunkMeshFormats {
    public static final ChunkVertexType COMPACT = new CompactChunkVertex();
    public static final ChunkVertexType LEGACY = new LegacyChunkVertex();

    public static ChunkVertexType getCurrent() {
        return RenderSystem.getDevice().getBackend() == GpuBackend.GL21 ? LEGACY : COMPACT;
    }
}
