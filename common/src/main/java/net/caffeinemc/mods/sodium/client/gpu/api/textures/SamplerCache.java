package net.caffeinemc.mods.sodium.client.gpu.api.textures;

public interface SamplerCache {
    GpuSampler getClampToEdge(FilterMode filter);

    GpuSampler getRepeat(FilterMode filter);

    GpuSampler get(FilterMode min, FilterMode mag, boolean clampToEdge, boolean mipmaps);
}
