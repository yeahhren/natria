package net.caffeinemc.mods.sodium.client.gpu.api.textures;

public interface GpuSampler {
    FilterMode minFilter();

    FilterMode magFilter();

    boolean clampToEdge();

    boolean useMipmaps();

    int glId();
}
