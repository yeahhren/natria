package net.caffeinemc.mods.sodium.client.gpu.api.device;

public enum GpuBackend {
    GL33("OpenGL 3.3"),
    GL21("OpenGL 2.1");

    private final String displayName;

    GpuBackend(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return this.displayName;
    }
}
