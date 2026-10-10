package net.caffeinemc.mods.sodium.client.gpu.api.buffers;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.GpuFence;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

public class MappableRingBuffer implements AutoCloseable {
    private static final int BUFFER_COUNT = 3;

    private final GpuBuffer[] buffers = new GpuBuffer[BUFFER_COUNT];
    private final @Nullable GpuFence[] fences = new GpuFence[BUFFER_COUNT];
    private int current;
    private final boolean fenced;

    public MappableRingBuffer(Supplier<String> label, int usage, long size) {
        this.fenced = RenderSystem.getDevice().getDeviceInfo().features().persistentMapping();

        for (int i = 0; i < BUFFER_COUNT; i++) {
            int index = i;
            this.buffers[i] = RenderSystem.getDevice().createBuffer(() -> label.get() + " #" + index, usage, size);
        }
    }

    public GpuBuffer currentBuffer() {
        GpuFence fence = this.fences[this.current];

        if (fence != null) {
            fence.awaitCompletion(Long.MAX_VALUE);
            fence.close();
            this.fences[this.current] = null;
        }

        return this.buffers[this.current];
    }

    public void rotate() {
        GpuFence previous = this.fences[this.current];

        if (previous != null) {
            previous.close();
        }

        if (this.fenced) {
            this.fences[this.current] = RenderSystem.getDevice().createCommandEncoder().createFence();
        }

        this.current = (this.current + 1) % BUFFER_COUNT;
    }

    @Override
    public void close() {
        for (int i = 0; i < BUFFER_COUNT; i++) {
            if (this.fences[i] != null) {
                this.fences[i].close();
                this.fences[i] = null;
            }

            this.buffers[i].close();
        }
    }
}
