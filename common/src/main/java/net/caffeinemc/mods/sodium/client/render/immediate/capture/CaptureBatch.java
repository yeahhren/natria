package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public class CaptureBatch {
    public static final int STRIDE = 40;
    public static final int MAX_SLOTS = 7;
    public static final int PARTICLE_STRIDE = 40;

    public static int slotLimit = 1;

    public final int[] slotTextures = new int[MAX_SLOTS];
    public final int[] slotFilters = new int[MAX_SLOTS];
    public int slotCount;

    public final CaptureState key = new CaptureState();
    public final Matrix4f projection = new Matrix4f();

    public long address;
    private int capacity;
    public int vertexCount;

    public float minX;
    public float minY;
    public float maxX;
    public float maxY;
    public boolean opaque;
    public boolean blended;

    public int firstVertex;

    public boolean particles;
    public final Matrix4f modelView = new Matrix4f();
    public final float[] particleAxes = new float[5];
    public int particleTexture;
    public boolean particleDepthMask;
    public int particleFlags;
    public float particleAlphaRef;
    public int particleCount;
    public long particleAddress;
    public long particleOffset;
    private int particleCapacity;

    public void reset(CaptureState state, Matrix4f projection) {
        this.key.copyKeyFrom(state);
        this.projection.set(projection);
        this.vertexCount = 0;
        this.minX = Float.POSITIVE_INFINITY;
        this.minY = Float.POSITIVE_INFINITY;
        this.maxX = Float.NEGATIVE_INFINITY;
        this.maxY = Float.NEGATIVE_INFINITY;
        this.opaque = true;
        this.blended = false;
        this.slotCount = 0;
        this.particles = false;
        this.particleCount = 0;
    }

    public void beginParticles(Matrix4f modelView, float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ,
                               int texture, boolean depthMask) {
        this.particles = true;
        this.modelView.set(modelView);
        this.particleAxes[0] = rotationX;
        this.particleAxes[1] = rotationZ;
        this.particleAxes[2] = rotationYZ;
        this.particleAxes[3] = rotationXY;
        this.particleAxes[4] = rotationXZ;
        this.particleTexture = texture;
        this.particleDepthMask = depthMask;
    }

    public boolean continuesParticles(float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ, int texture, boolean depthMask) {
        float[] axes = this.particleAxes;

        return this.particles && this.particleTexture == texture && this.particleDepthMask == depthMask
                && axes[0] == rotationX && axes[1] == rotationZ && axes[2] == rotationYZ && axes[3] == rotationXY && axes[4] == rotationXZ;
    }

    public long reserveParticle() {
        int required = (this.particleCount + 1) * PARTICLE_STRIDE;

        if (required > this.particleCapacity) {
            int capacity = Math.max(required, Math.max(this.particleCapacity * 2, PARTICLE_STRIDE * 1024));
            this.particleAddress = this.particleAddress == 0L ? MemoryUtil.nmemAlloc(capacity) : MemoryUtil.nmemRealloc(this.particleAddress, capacity);
            this.particleCapacity = capacity;
        }

        return this.particleAddress + (long) this.particleCount++ * PARTICLE_STRIDE;
    }

    private int findSlot(int texture, int filter) {
        for (int i = 0; i < this.slotCount; i++) {
            if (this.slotTextures[i] == texture && this.slotFilters[i] == filter) {
                return i;
            }
        }

        return -1;
    }

    public boolean accepts(CaptureState draw) {
        if (this.particles || !this.key.isCompatible(draw)) {
            return false;
        }

        if (this.key.projectionVersion != draw.projectionVersion) {
            if (!this.projection.equals(CaptureMatrices.PROJECTION.top())) {
                return false;
            }

            this.key.projectionVersion = draw.projectionVersion;
        }

        if (draw.texture == -1) {
            return true;
        }

        return this.findSlot(draw.texture, draw.textureFilter) >= 0 || this.slotCount < (this.key.lines ? 1 : slotLimit);
    }

    public int slot(CaptureState draw) {
        if (draw.texture == -1) {
            return 0;
        }

        int slot = this.findSlot(draw.texture, draw.textureFilter);

        if (slot < 0) {
            slot = this.slotCount++;
            this.slotTextures[slot] = draw.texture;
            this.slotFilters[slot] = draw.textureFilter;
        }

        return slot;
    }

    public long reserve(int vertices) {
        int required = (this.vertexCount + vertices) * STRIDE;

        if (required > this.capacity) {
            int capacity = Math.max(required, Math.max(this.capacity * 2, STRIDE * 1024));
            this.address = this.address == 0L ? MemoryUtil.nmemAlloc(capacity) : MemoryUtil.nmemRealloc(this.address, capacity);
            this.capacity = capacity;
        }

        long pointer = this.address + (long) this.vertexCount * STRIDE;
        this.vertexCount += vertices;

        return pointer;
    }

    public void include(float minX, float minY, float maxX, float maxY, boolean opaque, boolean blended) {
        this.blended |= blended;
        this.minX = Math.min(this.minX, minX);
        this.minY = Math.min(this.minY, minY);
        this.maxX = Math.max(this.maxX, maxX);
        this.maxY = Math.max(this.maxY, maxY);
        this.opaque &= opaque;
    }

    public boolean overlaps(float minX, float minY, float maxX, float maxY) {
        return minX < this.maxX && maxX > this.minX && minY < this.maxY && maxY > this.minY;
    }

    public int byteSize() {
        return this.vertexCount * STRIDE;
    }
}
