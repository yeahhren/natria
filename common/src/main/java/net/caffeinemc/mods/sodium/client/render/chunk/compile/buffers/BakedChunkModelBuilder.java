package net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers;

import net.minecraft.client.render.vertex.BufferBuilder;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionInfo;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import org.jspecify.annotations.NonNull;

public class BakedChunkModelBuilder implements ChunkModelBuilder {
    private final ChunkMeshBufferBuilder[] vertexBuffers;

    private BuiltSectionInfo.Builder renderData;

    private final ChunkVertexConsumer fallbackVertexConsumer = new ChunkVertexConsumer(this);

    public BakedChunkModelBuilder(ChunkMeshBufferBuilder[] vertexBuffers) {
        this.vertexBuffers = vertexBuffers;
    }

    @Override
    public ChunkMeshBufferBuilder getVertexBuffer(ModelQuadFacing facing) {
        return this.vertexBuffers[facing.ordinal()];
    }

    @Override
    public void addSprite(@NonNull TextureAtlasSprite sprite) {
        this.renderData.addSprite(sprite);
    }


    @Override
    public BufferBuilder asFallbackVertexConsumer(Material material, TranslucentGeometryCollector collector, int originX, int originY, int originZ) {
        return this.fallbackVertexConsumer.begin(material, collector, originX, originY, originZ);
    }

    @Override
    public void flushFallbackVertexConsumer() {
        this.fallbackVertexConsumer.flush();
    }

    public void destroy() {
        for (ChunkMeshBufferBuilder builder : this.vertexBuffers) {
            builder.destroy();
        }
    }

    public void begin(BuiltSectionInfo.Builder renderData, int sectionIndex) {
        this.renderData = renderData;

        for (var vertexBuffer : this.vertexBuffers) {
            vertexBuffer.start(sectionIndex);
        }
    }
}
