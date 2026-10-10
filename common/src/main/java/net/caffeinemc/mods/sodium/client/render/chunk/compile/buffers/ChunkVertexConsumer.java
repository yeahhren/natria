package net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers;

import net.caffeinemc.mods.sodium.api.util.NormI8;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class ChunkVertexConsumer {
    private static final int INITIAL_SIZE = 32768;
    private static final int STRIDE = 28;

    private final ChunkModelBuilder modelBuilder;
    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();

    @Nullable
    private BufferBuilder buffer;
    private boolean building;

    private Material material;
    @Nullable
    private TranslucentGeometryCollector collector;

    public ChunkVertexConsumer(ChunkModelBuilder modelBuilder) {
        this.modelBuilder = modelBuilder;
    }

    public BufferBuilder begin(Material material, @Nullable TranslucentGeometryCollector collector, int originX, int originY, int originZ) {
        if (this.buffer == null) {
            this.buffer = new BufferBuilder(INITIAL_SIZE);
        }

        if (this.building) {
            this.flush();
        }

        this.material = material;
        this.collector = collector;

        this.buffer.begin(GL11C.GL_QUADS, DefaultVertexFormat.BLOCK);
        this.buffer.offset(-originX, -originY, -originZ);
        this.building = true;

        return this.buffer;
    }

    public void flush() {
        if (!this.building) {
            return;
        }

        this.building = false;

        BufferBuilder buffer = this.buffer;
        int vertexCount = buffer.getVertexCount();
        ByteBuffer data = buffer.getBuffer().duplicate().order(ByteOrder.nativeOrder());

        buffer.end();
        buffer.offset(0.0, 0.0, 0.0);
        buffer.clear();

        for (int quadStart = 0; quadStart + 4 <= vertexCount; quadStart += 4) {
            for (int i = 0; i < 4; i++) {
                int base = (quadStart + i) * STRIDE;
                ChunkVertexEncoder.Vertex out = this.vertices[i];

                out.x = data.getFloat(base);
                out.y = data.getFloat(base + 4);
                out.z = data.getFloat(base + 8);
                out.color = data.getInt(base + 12);
                out.u = data.getFloat(base + 16);
                out.v = data.getFloat(base + 20);
                out.light = data.getInt(base + 24);
                out.ao = 1.0f;
            }

            this.writeQuad();
        }
    }

    private void writeQuad() {
        ChunkVertexEncoder.Vertex[] v = this.vertices;

        float dx0 = v[2].x - v[0].x;
        float dy0 = v[2].y - v[0].y;
        float dz0 = v[2].z - v[0].z;
        float dx1 = v[3].x - v[1].x;
        float dy1 = v[3].y - v[1].y;
        float dz1 = v[3].z - v[1].z;

        float nx = dy0 * dz1 - dz0 * dy1;
        float ny = dz0 * dx1 - dx0 * dz1;
        float nz = dx0 * dy1 - dy0 * dx1;

        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);

        if (length != 0.0f) {
            nx /= length;
            ny /= length;
            nz /= length;
        }

        int normal = NormI8.pack(nx, ny, nz);
        ModelQuadFacing facing = ModelQuadFacing.fromPackedNormal(normal);

        if (this.material.isTranslucent() && this.collector != null) {
            if (this.collector.appendQuad(v, facing, normal)) {
                return;
            }
        }

        this.modelBuilder.getVertexBuffer(facing).push(v, this.material);
    }
}
