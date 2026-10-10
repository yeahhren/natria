package net.caffeinemc.mods.sodium.client.gpu.api.commands;

public interface GpuFence extends AutoCloseable {
    @Override
    void close();

    boolean awaitCompletion(long timeoutNS);
}
