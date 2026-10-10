package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBufferSlice;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.CommandEncoder;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.GpuFence;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderTargetBinding;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public class GlCommandEncoder implements CommandEncoder {
    private final GlDevice device;
    @Nullable
    private GlRenderPass activePass;

    GlCommandEncoder(GlDevice device) {
        this.device = device;
    }

    @Override
    public RenderPass createRenderPass(Supplier<String> label) {
        return this.createRenderPass(label, null);
    }

    @Override
    public RenderPass createRenderPass(Supplier<String> label, @Nullable RenderTargetBinding target) {
        if (this.activePass != null) {
            throw new IllegalStateException("Close the existing render pass before creating a new one");
        }

        this.activePass = new GlRenderPass(this.device, this, target);
        return this.activePass;
    }

    void onPassClosed(GlRenderPass pass) {
        if (this.activePass == pass) {
            this.activePass = null;
        }
    }

    @Override
    public void writeToBuffer(GpuBufferSlice destination, ByteBuffer data) {
        if (data.remaining() > destination.length()) {
            throw new IllegalArgumentException("Data (" + data.remaining() + " bytes) does not fit in slice of " + destination.length() + " bytes");
        }

        GlBuffer buffer = (GlBuffer) destination.buffer();
        ByteBuffer persistent = buffer.persistentMapping();

        if (persistent != null) {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data), MemoryUtil.memAddress(persistent) + destination.offset(), data.remaining());
            return;
        }

        buffer.write(destination.offset(), data);
    }

    @Override
    public void copyToBuffer(GpuBufferSlice source, GpuBufferSlice target) {
        if (source.length() > target.length()) {
            throw new IllegalArgumentException("Source slice is larger than the target slice");
        }

        GlBuffer src = (GlBuffer) source.buffer();
        GlBuffer dst = (GlBuffer) target.buffer();
        long length = source.length();

        if (length == 0) {
            return;
        }

        if (src.isClientStorage() || dst.isClientStorage()) {
            ByteBuffer srcData = src.isClientStorage() ? src.clientStorage() : null;

            if (srcData != null) {
                this.writeToBuffer(target.slice(0, length), MemoryUtil.memSlice(srcData, (int) source.offset(), (int) length));
            } else {
                try (GpuBufferSlice.MappedView view = source.map(true, false)) {
                    this.writeToBuffer(target.slice(0, length), view.data());
                }
            }

            return;
        }

        GlCaps caps = this.device.caps();

        if (caps.arbCopyBuffer) {
            GL15C.glBindBuffer(GL31C.GL_COPY_READ_BUFFER, src.handle());
            GL15C.glBindBuffer(GL31C.GL_COPY_WRITE_BUFFER, dst.handle());
            GL31C.glCopyBufferSubData(GL31C.GL_COPY_READ_BUFFER, GL31C.GL_COPY_WRITE_BUFFER, source.offset(), target.offset(), length);
            GL15C.glBindBuffer(GL31C.GL_COPY_READ_BUFFER, 0);
            GL15C.glBindBuffer(GL31C.GL_COPY_WRITE_BUFFER, 0);
            return;
        }

        ByteBuffer staging = MemoryUtil.memAlloc(Math.toIntExact(length));

        try {
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, src.handle());
            GL15C.glGetBufferSubData(GL15C.GL_ARRAY_BUFFER, source.offset(), staging);
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, dst.handle());
            GL15C.glBufferSubData(GL15C.GL_ARRAY_BUFFER, target.offset(), staging);
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, 0);
        } finally {
            MemoryUtil.memFree(staging);
        }
    }

    @Override
    public GpuFence createFence() {
        return new GlFence(this.device.caps().arbSync && this.device.isModern());
    }

    @Override
    public void submit() { /* No-op */ }
}
