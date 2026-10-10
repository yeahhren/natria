package net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers;

import net.minecraft.client.render.vertex.BufferBuilder;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import org.jspecify.annotations.NonNull;

public interface ChunkModelBuilder {
    ChunkMeshBufferBuilder getVertexBuffer(ModelQuadFacing facing);

    void addSprite(@NonNull TextureAtlasSprite sprite);

    /**
     * <b>This method should not be used unless absolutely necessary!</b> It exists only for compatibility purposes.
     * Prefer using the other methods in this class instead as they are more efficient.
     *
     * <p>Returns a {@link BufferBuilder} which adds geometry to this model builder using the given {@link Material}.
     * The returned buffer expects quads in the block vertex format, with positions given in world space. Geometry is
     * added to this model builder once {@link #flushFallbackVertexConsumer()} is called. The returned buffer may be a
     * reused object, so it must not be stored or cached in any way by the caller.
     *
     * @param material the material that should be used for geometry pushed to the vertex consumer
     * @return the fallback vertex consumer which adds geometry to this model builder
     */
    BufferBuilder asFallbackVertexConsumer(Material material, TranslucentGeometryCollector collector, int originX, int originY, int originZ);

    void flushFallbackVertexConsumer();
}
