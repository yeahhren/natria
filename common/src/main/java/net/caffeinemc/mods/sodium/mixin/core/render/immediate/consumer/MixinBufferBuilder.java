package net.caffeinemc.mods.sodium.mixin.core.render.immediate.consumer;

import net.caffeinemc.mods.sodium.api.memory.MemoryIntrinsics;
import net.caffeinemc.mods.sodium.api.vertex.serializer.VertexSerializerRegistry;
import net.caffeinemc.mods.sodium.client.render.vertex.buffer.BufferBuilderExtension;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.VertexFormat;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.nio.ByteBuffer;

@Mixin(BufferBuilder.class)
public abstract class MixinBufferBuilder implements BufferBuilderExtension {
    @Shadow
    private ByteBuffer byteBuffer;

    @Shadow
    private int vertexCount;

    @Shadow
    private VertexFormat format;

    @Shadow
    private double offsetX;

    @Shadow
    private double offsetY;

    @Shadow
    private double offsetZ;

    @Shadow
    protected abstract void grow(int amount);

    @Override
    public void sodium$duplicateVertex() {
        if (this.vertexCount == 0) {
            return;
        }

        int vertexSize = this.format.getVertexSize();

        this.grow(this.format.getIntSize());

        long head = MemoryUtil.memAddress0(this.byteBuffer) + (long) this.vertexCount * vertexSize;
        MemoryIntrinsics.copyMemory(head - vertexSize, head, vertexSize);

        this.vertexCount++;
    }

    @Override
    public void push(MemoryStack stack, long src, int count, VertexFormat format) {
        int vertexSize = this.format.getVertexSize();
        int length = count * vertexSize;

        this.grow(count * this.format.getIntSize());

        long dst = MemoryUtil.memAddress0(this.byteBuffer) + (long) this.vertexCount * vertexSize;

        if (format == this.format) {
            MemoryIntrinsics.copyMemory(src, dst, length);
        } else {
            this.copySlow(src, dst, count, format);
        }

        if (this.offsetX != 0.0 || this.offsetY != 0.0 || this.offsetZ != 0.0) {
            this.applyOffset(dst, count, vertexSize);
        }

        this.vertexCount += count;
    }

    @Unique
    private void applyOffset(long ptr, int count, int vertexSize) {
        int position = this.format.getElements().indexOf(DefaultVertexFormat.POSITION_ELEMENT);

        if (position < 0) {
            return;
        }

        long base = ptr + this.format.getOffset(position);

        for (int i = 0; i < count; i++) {
            long vertex = base + (long) i * vertexSize;

            MemoryIntrinsics.putFloat(vertex, (float) (MemoryUtil.memGetFloat(vertex) + this.offsetX));
            MemoryIntrinsics.putFloat(vertex + 4L, (float) (MemoryUtil.memGetFloat(vertex + 4L) + this.offsetY));
            MemoryIntrinsics.putFloat(vertex + 8L, (float) (MemoryUtil.memGetFloat(vertex + 8L) + this.offsetZ));
        }
    }

    @Unique
    private void copySlow(long src, long dst, int count, VertexFormat format) {
        VertexSerializerRegistry.instance()
                .get(format, this.format)
                .serialize(src, dst, count);
    }
}
