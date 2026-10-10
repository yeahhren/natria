package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.FilterMode;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.SamplerCache;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL33C;

public class GlSamplerCache implements SamplerCache {
    private final GlDevice device;
    private final Int2ObjectOpenHashMap<GlSampler> samplers = new Int2ObjectOpenHashMap<>();

    GlSamplerCache(GlDevice device) {
        this.device = device;
    }

    @Override
    public GpuSampler getClampToEdge(FilterMode filter) {
        return this.get(filter, filter, true, false);
    }

    @Override
    public GpuSampler getRepeat(FilterMode filter) {
        return this.get(filter, filter, false, false);
    }

    @Override
    public GpuSampler get(FilterMode min, FilterMode mag, boolean clampToEdge, boolean mipmaps) {
        int key = min.ordinal() | (mag.ordinal() << 1) | ((clampToEdge ? 1 : 0) << 2) | ((mipmaps ? 1 : 0) << 3);
        GlSampler sampler = this.samplers.get(key);

        if (sampler == null) {
            sampler = new GlSampler(min, mag, clampToEdge, mipmaps, this.device.caps().features.samplerObjects());
            this.samplers.put(key, sampler);
        }

        return sampler;
    }

    public static class GlSampler implements GpuSampler {
        private final FilterMode min;
        private final FilterMode mag;
        private final boolean clamp;
        private final boolean mipmaps;
        private final int handle;

        GlSampler(FilterMode min, FilterMode mag, boolean clamp, boolean mipmaps, boolean useSamplerObjects) {
            this.min = min;
            this.mag = mag;
            this.clamp = clamp;
            this.mipmaps = mipmaps;

            if (useSamplerObjects) {
                this.handle = GL33C.glGenSamplers();
                GL33C.glSamplerParameteri(this.handle, GL11C.GL_TEXTURE_MIN_FILTER, minFilter(min, mipmaps));
                GL33C.glSamplerParameteri(this.handle, GL11C.GL_TEXTURE_MAG_FILTER, mag == FilterMode.LINEAR ? GL11C.GL_LINEAR : GL11C.GL_NEAREST);
                int wrap = clamp ? GL12C.GL_CLAMP_TO_EDGE : GL11C.GL_REPEAT;
                GL33C.glSamplerParameteri(this.handle, GL11C.GL_TEXTURE_WRAP_S, wrap);
                GL33C.glSamplerParameteri(this.handle, GL11C.GL_TEXTURE_WRAP_T, wrap);
            } else {
                this.handle = 0;
            }
        }

        void applyToBoundTexture() {
            int wrap = this.clamp ? GL12C.GL_CLAMP_TO_EDGE : GL11C.GL_REPEAT;
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, minFilter(this.min, this.mipmaps));
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, this.mag == FilterMode.LINEAR ? GL11C.GL_LINEAR : GL11C.GL_NEAREST);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S, wrap);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T, wrap);
        }

        private static int minFilter(FilterMode min, boolean mipmaps) {
            if (mipmaps) {
                return min == FilterMode.LINEAR ? GL11C.GL_LINEAR_MIPMAP_LINEAR : GL11C.GL_NEAREST_MIPMAP_LINEAR;
            }

            return min == FilterMode.LINEAR ? GL11C.GL_LINEAR : GL11C.GL_NEAREST;
        }

        @Override
        public FilterMode minFilter() {
            return this.min;
        }

        @Override
        public FilterMode magFilter() {
            return this.mag;
        }

        @Override
        public boolean clampToEdge() {
            return this.clamp;
        }

        @Override
        public boolean useMipmaps() {
            return this.mipmaps;
        }

        @Override
        public int glId() {
            return this.handle;
        }
    }
}
