package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBufferSlice;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL44C;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.function.Supplier;

public class GlBuffer implements GpuBuffer {
    private static final Runnable NO_OP = () -> { };

    private final GlDevice device;
    private final Supplier<String> label;
    private final int usage;
    private final long size;
    private final Mode mode;

    private int handle;
    @Nullable
    private ByteBuffer clientStorage;
    @Nullable
    private ByteBuffer persistentMapping;
    private boolean closed;
    private boolean mapped;

    @Nullable
    private GlTexelBufferView texelView;

    public GlBuffer(GlDevice device, Supplier<String> label, int usage, long size, @Nullable ByteBuffer initialData) {
        this.device = device;
        this.label = label;
        this.usage = usage;
        this.size = size;

        GlCaps caps = device.caps();
        boolean modern = device.isModern();
        boolean clientOnly = !modern && (usage & (USAGE_VERTEX | USAGE_INDEX | USAGE_INDIRECT_PARAMETERS)) == 0
                && (usage & (USAGE_UNIFORM | USAGE_UNIFORM_TEXEL_BUFFER)) != 0;

        if (clientOnly) {
            this.mode = Mode.CLIENT;
            this.clientStorage = MemoryUtil.memCalloc(Math.toIntExact(size));

            if (initialData != null) {
                MemoryUtil.memCopy(MemoryUtil.memAddress(initialData), MemoryUtil.memAddress(this.clientStorage), initialData.remaining());
            }

            return;
        }

        this.handle = GL15C.glGenBuffers();
        int target = GlBufferBinding.bindForWrite(caps, this.handle);

        if (modern && caps.arbBufferStorage) {
            int flags = GL44C.GL_DYNAMIC_STORAGE_BIT;
            boolean persistent = (usage & (USAGE_MAP_WRITE | USAGE_MAP_READ)) != 0;

            if (persistent) {
                flags |= GL44C.GL_MAP_PERSISTENT_BIT | GL44C.GL_MAP_COHERENT_BIT;
                if ((usage & USAGE_MAP_WRITE) != 0) flags |= GL30C.GL_MAP_WRITE_BIT;
                if ((usage & USAGE_MAP_READ) != 0) flags |= GL30C.GL_MAP_READ_BIT;
            }

            if ((usage & USAGE_HINT_CLIENT_STORAGE) != 0) {
                flags |= GL44C.GL_CLIENT_STORAGE_BIT;
            }

            if (initialData != null) {
                GL44C.glBufferStorage(target, initialData, flags);
            } else {
                GL44C.nglBufferStorage(target, size, MemoryUtil.NULL, flags);
            }

            if (persistent) {
                int access = flags & (GL30C.GL_MAP_WRITE_BIT | GL30C.GL_MAP_READ_BIT | GL44C.GL_MAP_PERSISTENT_BIT | GL44C.GL_MAP_COHERENT_BIT);
                this.persistentMapping = GL30C.glMapBufferRange(target, 0, size, access);

                if (this.persistentMapping == null) {
                    throw new IllegalStateException("Failed to persistently map buffer " + label.get());
                }

                this.mode = Mode.PERSISTENT;
            } else {
                this.mode = Mode.IMMUTABLE;
            }
        } else {
            int hint = (usage & (USAGE_MAP_WRITE | USAGE_UNIFORM)) != 0 ? GL15C.GL_STREAM_DRAW : GL15C.GL_STATIC_DRAW;

            if (initialData != null) {
                GL15C.glBufferData(target, initialData, hint);
            } else {
                GL15C.glBufferData(target, size, hint);
            }

            this.mode = Mode.MUTABLE;
        }

        GlBufferBinding.unbindAfterWrite(caps, target);
    }

    public int handle() {
        return this.handle;
    }

    public boolean isClientStorage() {
        return this.mode == Mode.CLIENT;
    }

    @Nullable
    public ByteBuffer clientStorage() {
        return this.clientStorage;
    }

    @Nullable
    public ByteBuffer persistentMapping() {
        return this.persistentMapping;
    }

    public String label() {
        return this.label.get();
    }

    @Override
    public long size() {
        return this.size;
    }

    @Override
    public int usage() {
        return this.usage;
    }

    @Override
    public boolean isClosed() {
        return this.closed;
    }

    @Override
    public GpuBufferSlice.MappedView mapRange(long offset, long length, boolean read, boolean write) {
        if (this.closed) {
            throw new IllegalStateException("Buffer has been closed: " + this.label.get());
        }

        GpuBufferSlice slice = new GpuBufferSlice(this, offset, length);

        if (this.mode == Mode.CLIENT) {
            return new GpuBufferSlice.MappedView(slice, MemoryUtil.memSlice(this.clientStorage, (int) offset, (int) length), NO_OP);
        }

        if (this.mode == Mode.PERSISTENT) {
            return new GpuBufferSlice.MappedView(slice, MemoryUtil.memSlice(this.persistentMapping, (int) offset, (int) length), NO_OP);
        }

        if (this.mapped) {
            throw new IllegalStateException("Buffer is already mapped: " + this.label.get());
        }

        GlCaps caps = this.device.caps();

        if (caps.arbMapBufferRange && !read) {
            int target = GlBufferBinding.bindForWrite(caps, this.handle);
            int access = GL30C.GL_MAP_WRITE_BIT | GL30C.GL_MAP_INVALIDATE_RANGE_BIT;
            ByteBuffer data = GL30C.glMapBufferRange(target, offset, length, access);
            GlBufferBinding.unbindAfterWrite(caps, target);

            if (data == null) {
                throw new IllegalStateException("Failed to map buffer " + this.label.get());
            }

            this.mapped = true;

            return new GpuBufferSlice.MappedView(slice, data, () -> {
                int t = GlBufferBinding.bindForWrite(caps, this.handle);
                GL15C.glUnmapBuffer(t);
                GlBufferBinding.unbindAfterWrite(caps, t);
                this.mapped = false;
            });
        }

        ByteBuffer staging = MemoryUtil.memAlloc(Math.toIntExact(length));

        if (read) {
            int target = GlBufferBinding.bindForWrite(caps, this.handle);
            GL15C.glGetBufferSubData(target, offset, staging);
            GlBufferBinding.unbindAfterWrite(caps, target);
        }

        this.mapped = true;

        return new GpuBufferSlice.MappedView(slice, staging, () -> {
            if (write) {
                int t = GlBufferBinding.bindForWrite(caps, this.handle);
                GL15C.glBufferSubData(t, offset, staging);
                GlBufferBinding.unbindAfterWrite(caps, t);
            }

            MemoryUtil.memFree(staging);
            this.mapped = false;
        });
    }

    public void write(long offset, ByteBuffer data) {
        if (this.mode == Mode.CLIENT) {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data), MemoryUtil.memAddress(this.clientStorage) + offset, data.remaining());
            return;
        }

        GlCaps caps = this.device.caps();
        int target = GlBufferBinding.bindForWrite(caps, this.handle);
        GL15C.glBufferSubData(target, offset, data);
        GlBufferBinding.unbindAfterWrite(caps, target);
    }

    GlTexelBufferView getOrCreateTexelView(int internalFormat) {
        if (this.texelView == null || this.texelView.internalFormat() != internalFormat) {
            if (this.texelView != null) {
                this.texelView.delete();
            }

            this.texelView = GlTexelBufferView.create(this.handle, internalFormat);
        }

        return this.texelView;
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }

        this.closed = true;

        if (this.texelView != null) {
            this.texelView.delete();
            this.texelView = null;
        }

        if (this.mode == Mode.CLIENT) {
            MemoryUtil.memFree(this.clientStorage);
            this.clientStorage = null;
            return;
        }

        if (this.persistentMapping != null) {
            GlCaps caps = this.device.caps();
            int target = GlBufferBinding.bindForWrite(caps, this.handle);
            GL15C.glUnmapBuffer(target);
            GlBufferBinding.unbindAfterWrite(caps, target);
            this.persistentMapping = null;
        }

        GL15C.glDeleteBuffers(this.handle);
        this.handle = 0;
    }

    @Override
    public String toString() {
        return "GlBuffer[" + this.label.get() + ", " + this.size + " bytes, " + this.mode + "]";
    }

    enum Mode {
        CLIENT,
        MUTABLE,
        IMMUTABLE,
        PERSISTENT
    }

    static int copyReadTarget(GlCaps caps) {
        return caps.arbCopyBuffer ? GL31C.GL_COPY_READ_BUFFER : GL15C.GL_ARRAY_BUFFER;
    }
}
