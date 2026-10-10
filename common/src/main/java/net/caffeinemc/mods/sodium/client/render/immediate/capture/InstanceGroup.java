package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

public class InstanceGroup {
    public static final int VECTORS = 7;
    public static final int STRIDE = VECTORS * 16;
    public static final int CUBOID_STRIDE = 128;

    public final CaptureState key = new CaptureState();
    public final Matrix4f projection = new Matrix4f();
    public final Vector3f light0 = new Vector3f();
    public final Vector3f light1 = new Vector3f();

    public final int[] slotTextures = new int[CaptureBatch.MAX_SLOTS];
    public final int[] slotFilters = new int[CaptureBatch.MAX_SLOTS];
    public int slotCount;

    public CuboidGeometry geometry;
    public int lightsVersion;

    public long address;
    private int capacity;
    public int instanceCount;
    public int firstInstance;

    public boolean cuboid;
    public int arrayBucket = -1;
    public long mirroredAddress;
    private int mirroredCapacity;
    public int mirroredCount;

    public void reset(CuboidGeometry geometry, CaptureState state, Matrix4f projection, int lightsVersion) {
        this.geometry = geometry;
        this.key.copyKeyFrom(state);
        this.projection.set(projection);
        this.lightsVersion = lightsVersion;
        this.light0.set(CaptureFixedFunction.LIGHT_0_EYE);
        this.light1.set(CaptureFixedFunction.LIGHT_1_EYE);
        this.slotCount = 0;
        this.instanceCount = 0;
        this.cuboid = geometry == null;
        this.arrayBucket = -1;
        this.mirroredCount = 0;
    }

    public boolean matches(CuboidGeometry geometry, CaptureState draw, int lightsVersion) {
        if (!this.matchesState(geometry, draw, lightsVersion)) {
            return false;
        }

        if (draw.texture == -1) {
            return true;
        }

        return this.findSlot(draw.texture, draw.textureFilter) >= 0 || this.slotCount < CaptureBatch.slotLimit;
    }

    public boolean matchesState(CuboidGeometry geometry, CaptureState draw, int lightsVersion) {
        if (this.geometry != geometry || !this.key.isCompatible(draw)) {
            return false;
        }

        if (this.lightsVersion != lightsVersion) {
            if (!this.light0.equals(CaptureFixedFunction.LIGHT_0_EYE) || !this.light1.equals(CaptureFixedFunction.LIGHT_1_EYE)) {
                return false;
            }

            this.lightsVersion = lightsVersion;
        }

        if (this.key.projectionVersion != draw.projectionVersion) {
            if (!this.projection.equals(CaptureMatrices.PROJECTION.top())) {
                return false;
            }

            this.key.projectionVersion = draw.projectionVersion;
        }

        return true;
    }

    private int findSlot(int texture, int filter) {
        for (int i = 0; i < this.slotCount; i++) {
            if (this.slotTextures[i] == texture && this.slotFilters[i] == filter) {
                return i;
            }
        }

        return -1;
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

    public long reserve() {
        int required = (this.instanceCount + 1) * STRIDE;

        if (required > this.capacity) {
            int capacity = Math.max(required, Math.max(this.capacity * 2, STRIDE * 64));
            this.address = this.address == 0L ? MemoryUtil.nmemAlloc(capacity) : MemoryUtil.nmemRealloc(this.address, capacity);
            this.capacity = capacity;
        }

        long pointer = this.address + (long) this.instanceCount * STRIDE;
        this.instanceCount++;

        return pointer;
    }

    public long reserveCuboid(boolean mirrored) {
        if (mirrored) {
            int required = (this.mirroredCount + 1) * CUBOID_STRIDE;

            if (required > this.mirroredCapacity) {
                int capacity = Math.max(required, Math.max(this.mirroredCapacity * 2, CUBOID_STRIDE * 64));
                this.mirroredAddress = this.mirroredAddress == 0L ? MemoryUtil.nmemAlloc(capacity) : MemoryUtil.nmemRealloc(this.mirroredAddress, capacity);
                this.mirroredCapacity = capacity;
            }

            return this.mirroredAddress + (long) this.mirroredCount++ * CUBOID_STRIDE;
        }

        int required = (this.instanceCount + 1) * CUBOID_STRIDE;

        if (required > this.capacity) {
            int capacity = Math.max(required, Math.max(this.capacity * 2, CUBOID_STRIDE * 64));
            this.address = this.address == 0L ? MemoryUtil.nmemAlloc(capacity) : MemoryUtil.nmemRealloc(this.address, capacity);
            this.capacity = capacity;
        }

        return this.address + (long) this.instanceCount++ * CUBOID_STRIDE;
    }

    public int byteSize() {
        return this.instanceCount * STRIDE;
    }
}
