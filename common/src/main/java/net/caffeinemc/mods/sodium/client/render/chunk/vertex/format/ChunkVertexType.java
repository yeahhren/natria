package net.caffeinemc.mods.sodium.client.render.chunk.vertex.format;

import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;

public interface ChunkVertexType {
    VertexFormat getVertexFormat();

    ChunkVertexEncoder getEncoder();
}
