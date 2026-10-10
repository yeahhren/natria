package net.caffeinemc.mods.sodium.client.gpu.api.textures;

import java.util.function.IntSupplier;

public interface GpuTextureView {
    int glId();

    static GpuTextureView of(IntSupplier id) {
        return id::getAsInt;
    }
}
