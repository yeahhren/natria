package net.caffeinemc.mods.sodium.client.gpu.api.buffers;

import java.nio.ByteBuffer;

public interface DynamicGpuDataStorage<T extends DynamicGpuDataStorage.DynamicGpuData> extends AutoCloseable {
    void endFrame();

    GpuBufferSlice writeData(T gpuData);

    int usage();

    @Override
    void close();

    interface DynamicGpuData {
        void write(ByteBuffer byteBuffer);
    }
}
