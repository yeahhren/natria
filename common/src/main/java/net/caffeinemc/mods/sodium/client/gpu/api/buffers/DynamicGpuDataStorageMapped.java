package net.caffeinemc.mods.sodium.client.gpu.api.buffers;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.util.Mth;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class DynamicGpuDataStorageMapped<T extends DynamicGpuDataStorage.DynamicGpuData> implements DynamicGpuDataStorage<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger("Sodium-DynamicGpuDataStorage");

    private final List<MappableRingBuffer> oldBuffers = new ArrayList<>();
    private final int blockSize;
    private final String label;
    private final int usage;

    private MappableRingBuffer ringBuffer;
    private int nextBlock;
    private int capacity;
    private @Nullable T lastData;

    public DynamicGpuDataStorageMapped(String label, int dataSize, int usage, int initialCapacity) {
        int alignment = RenderSystem.getDevice().getDeviceInfo().limits().minUniformOffsetAlignment();

        this.label = label;
        this.usage = usage;
        this.blockSize = (usage & GpuBuffer.USAGE_UNIFORM) != 0 ? Mth.roundToward(dataSize, alignment) : dataSize;
        this.capacity = Mth.smallestEncompassingPowerOfTwo(initialCapacity);
        this.ringBuffer = this.createRingBuffer();
    }

    private MappableRingBuffer createRingBuffer() {
        return new MappableRingBuffer(() -> this.label + " x" + this.blockSize, this.usage | GpuBuffer.USAGE_MAP_WRITE, (long) this.blockSize * this.capacity);
    }

    @Override
    public void endFrame() {
        this.nextBlock = 0;
        this.lastData = null;
        this.ringBuffer.rotate();

        if (!this.oldBuffers.isEmpty()) {
            for (MappableRingBuffer oldBuffer : this.oldBuffers) {
                oldBuffer.close();
            }

            this.oldBuffers.clear();
        }
    }

    @Override
    public GpuBufferSlice writeData(T gpuData) {
        if (this.lastData != null && this.lastData.equals(gpuData)) {
            return this.ringBuffer.currentBuffer().slice((long) (this.nextBlock - 1) * this.blockSize, this.blockSize);
        }

        if (this.nextBlock >= this.capacity) {
            int newCapacity = this.capacity * 2;
            LOGGER.info("Resizing {}, capacity limit of {} reached during a single frame. New capacity will be {}.", this.label, this.capacity, newCapacity);

            this.capacity = newCapacity;
            this.nextBlock = 0;
            this.lastData = null;
            this.oldBuffers.add(this.ringBuffer);
            this.ringBuffer = this.createRingBuffer();
        }

        long offset = (long) this.nextBlock * this.blockSize;
        GpuBufferSlice slice = this.ringBuffer.currentBuffer().slice(offset, this.blockSize);

        try (GpuBufferSlice.MappedView view = slice.map(false, true)) {
            gpuData.write(view.data());
        }

        this.nextBlock++;
        this.lastData = gpuData;

        return slice;
    }

    @Override
    public int usage() {
        return this.usage;
    }

    @Override
    public void close() {
        this.ringBuffer.close();

        for (MappableRingBuffer oldBuffer : this.oldBuffers) {
            oldBuffer.close();
        }

        this.oldBuffers.clear();
    }
}
