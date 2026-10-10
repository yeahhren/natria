package net.caffeinemc.mods.sodium.client.gpu.api.buffers;

import java.nio.ByteBuffer;

public record GpuBufferSlice(GpuBuffer buffer, long offset, long length) {
    public GpuBufferSlice slice(long offset, long length) {
        if (offset < 0 || length < 0 || offset + length > this.length) {
            throw new IllegalArgumentException("Slice [" + offset + ", " + (offset + length) + ") out of bounds for slice of length " + this.length);
        }

        return new GpuBufferSlice(this.buffer, this.offset + offset, length);
    }

    public MappedView map(boolean read, boolean write) {
        return this.buffer.mapRange(this.offset, this.length, read, write);
    }

    public record MappedView(GpuBufferSlice slice, ByteBuffer data, Runnable onClose) implements AutoCloseable {
        @Override
        public void close() {
            this.onClose.run();
        }
    }
}
