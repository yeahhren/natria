package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import org.lwjgl.opengl.APPLEFlushBufferRange;
import org.lwjgl.opengl.ARBSync;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

public class StreamBuffer {
    private static final int SEGMENTS = 4;
    private static final long ALIGNMENT = 64L;

    private static final int MODE_ORPHAN = 0;
    private static final int MODE_APPLE = 1;
    private static final int MODE_MAP_RANGE = 2;

    private final int handle;
    private final int mode;
    private final long capacity;
    private final long segmentSize;
    private final long[] fences = new long[SEGMENTS];

    private long head;
    private int segment;
    private int firstSegment;
    private int lastSegment;

    private long staging;
    private long stagingCapacity;

    private long pending;
    private long pendingOffset;
    private long pendingSize;
    private boolean pendingOrphan;

    public StreamBuffer(long capacity) {
        var caps = GL.getCapabilities();

        this.capacity = capacity;
        this.segmentSize = capacity / SEGMENTS;
        this.handle = GL15.glGenBuffers();

        if (!caps.GL_ARB_sync && !caps.OpenGL32) {
            this.mode = MODE_ORPHAN;
        } else if (caps.GL_APPLE_flush_buffer_range) {
            this.mode = MODE_APPLE;
        } else if (caps.OpenGL30 || caps.GL_ARB_map_buffer_range) {
            this.mode = MODE_MAP_RANGE;
        } else {
            this.mode = MODE_ORPHAN;
        }

        if (this.mode != MODE_ORPHAN) {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.handle);
            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, capacity, 0L, GL15.GL_STREAM_DRAW);

            if (this.mode == MODE_APPLE) {
                APPLEFlushBufferRange.glBufferParameteriAPPLE(GL15.GL_ARRAY_BUFFER, APPLEFlushBufferRange.GL_BUFFER_SERIALIZED_MODIFY_APPLE, 0);
                APPLEFlushBufferRange.glBufferParameteriAPPLE(GL15.GL_ARRAY_BUFFER, APPLEFlushBufferRange.GL_BUFFER_FLUSHING_UNMAP_APPLE, 0);
            }

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }
    }

    public int handle() {
        return this.handle;
    }

    public long begin(long size) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.handle);

        this.pendingSize = size;
        this.pendingOrphan = this.mode == MODE_ORPHAN || size > this.segmentSize;

        if (this.pendingOrphan) {
            if (size > this.stagingCapacity) {
                this.stagingCapacity = Math.max(size, this.stagingCapacity * 2);
                this.staging = this.staging == 0L ? MemoryUtil.nmemAlloc(this.stagingCapacity) : MemoryUtil.nmemRealloc(this.staging, this.stagingCapacity);
            }

            this.pending = this.staging;

            return this.pending;
        }

        long offset = (this.head + ALIGNMENT - 1) & -ALIGNMENT;

        if (offset + size > this.capacity) {
            offset = 0L;
        }

        int first = (int) (offset / this.segmentSize);
        int last = (int) ((offset + size - 1) / this.segmentSize);

        for (int next = first; next <= last; next++) {
            if (next != this.segment) {
                this.await(next);
            }
        }

        this.segment = last;
        this.firstSegment = first;
        this.lastSegment = last;
        this.pendingOffset = offset;
        this.head = offset + size;

        if (this.mode == MODE_APPLE) {
            long pointer = GL15.nglMapBuffer(GL15.GL_ARRAY_BUFFER, GL15.GL_WRITE_ONLY);
            this.pending = pointer == 0L ? 0L : pointer + offset;
        } else {
            this.pending = GL30C.nglMapBufferRange(GL15.GL_ARRAY_BUFFER, offset, size, GL30C.GL_MAP_WRITE_BIT
                    | GL30C.GL_MAP_UNSYNCHRONIZED_BIT | GL30C.GL_MAP_FLUSH_EXPLICIT_BIT | GL30C.GL_MAP_INVALIDATE_RANGE_BIT);
        }

        if (this.pending == 0L) {
            throw new IllegalStateException("Failed to map the stream buffer");
        }

        return this.pending;
    }

    public long end() {
        if (this.pendingOrphan) {
            if (this.mode == MODE_ORPHAN) {
                GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, this.pendingSize, this.pending, GL15.GL_STREAM_DRAW);
            } else {
                this.orphan(this.pendingSize);
                GL15.nglBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, this.pendingSize, this.pending);
            }

            return 0L;
        }

        if (this.mode == MODE_APPLE) {
            APPLEFlushBufferRange.glFlushMappedBufferRangeAPPLE(GL15.GL_ARRAY_BUFFER, this.pendingOffset, this.pendingSize);
        } else {
            GL30C.glFlushMappedBufferRange(GL15.GL_ARRAY_BUFFER, 0L, this.pendingSize);
        }

        GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER);

        return this.pendingOffset;
    }

    public void release() {
        if (this.mode == MODE_ORPHAN) {
            return;
        }

        long fence = ARBSync.glFenceSync(ARBSync.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);

        for (int i = this.firstSegment; i <= this.lastSegment; i++) {
            long previous = this.fences[i];
            this.fences[i] = fence;

            if (previous != 0L && !this.isReferenced(previous)) {
                ARBSync.glDeleteSync(previous);
            }
        }
    }

    private void await(int index) {
        long fence = this.fences[index];

        if (fence == 0L) {
            return;
        }

        ARBSync.glClientWaitSync(fence, ARBSync.GL_SYNC_FLUSH_COMMANDS_BIT, Long.MAX_VALUE);

        for (int i = 0; i < SEGMENTS; i++) {
            if (this.fences[i] == fence) {
                this.fences[i] = 0L;
            }
        }

        ARBSync.glDeleteSync(fence);
    }

    private boolean isReferenced(long fence) {
        for (long existing : this.fences) {
            if (existing == fence) {
                return true;
            }
        }

        return false;
    }

    private void orphan(long size) {
        GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, Math.max(this.capacity, size), 0L, GL15.GL_STREAM_DRAW);

        for (int i = 0; i < SEGMENTS; i++) {
            long fence = this.fences[i];

            if (fence != 0L) {
                this.fences[i] = 0L;

                if (!this.isReferenced(fence)) {
                    ARBSync.glDeleteSync(fence);
                }
            }
        }

        this.head = size;
        this.firstSegment = 0;
        this.lastSegment = (int) Math.min(SEGMENTS - 1, (size - 1) / this.segmentSize);
        this.segment = this.lastSegment;
    }
}
