package net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30C;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CuboidTextures {
    private static final int TARGET = GL30C.GL_TEXTURE_2D_ARRAY;
    private static final long BUCKET_BYTES = 32L << 20;
    private static final int MIN_LAYERS = 8;
    private static final int MAX_LAYERS = 256;
    private static final int MAX_SIZE = 1024;

    private static final Int2IntOpenHashMap ENTRIES = new Int2IntOpenHashMap();
    private static final IntOpenHashSet REJECTED = new IntOpenHashSet();
    private static final List<Bucket> BUCKETS = new ArrayList<>();

    private static int framebuffer;
    private static int frame;

    static {
        ENTRIES.defaultReturnValue(-1);
    }

    public static boolean isSupported() {
        var caps = GL.getCapabilities();

        return (caps.OpenGL30 || caps.GL_EXT_texture_array) && (caps.OpenGL30 || caps.GL_ARB_framebuffer_object);
    }

    public static void beginFrame() {
        frame++;
    }

    public static int arrayTexture(int bucket) {
        return BUCKETS.get(bucket).texture;
    }

    public static int resolve(int texture) {
        int entry = ENTRIES.get(texture);

        if (entry != -1) {
            BUCKETS.get(entry >>> 16).lastUsed[entry & 0xFFFF] = frame;
            return entry;
        }

        if (REJECTED.contains(texture)) {
            return -1;
        }

        int previous = GlStateManager.TEXTURES[GlStateManager.texture].texture;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);

        if (width <= 0 || height <= 0 || width > MAX_SIZE || height > MAX_SIZE) {
            REJECTED.add(texture);
            return -1;
        }

        int index = bucketFor(width, height);
        Bucket bucket = BUCKETS.get(index);
        int layer = bucket.allocate();

        if (layer < 0) {
            return -1;
        }

        int owner = bucket.owners[layer];

        if (owner != 0) {
            ENTRIES.remove(owner);
            bucket.owners[layer] = 0;
        }

        if (!copy(texture, bucket, layer)) {
            REJECTED.add(texture);
            return -1;
        }

        bucket.owners[layer] = texture;
        bucket.lastUsed[layer] = frame;
        entry = (index << 16) | layer;
        ENTRIES.put(texture, entry);

        return entry;
    }

    public static void invalidate(int texture) {
        REJECTED.remove(texture);
        int entry = ENTRIES.remove(texture);

        if (entry != -1) {
            Bucket bucket = BUCKETS.get(entry >>> 16);
            bucket.owners[entry & 0xFFFF] = 0;
            bucket.lastUsed[entry & 0xFFFF] = Integer.MIN_VALUE;
        }
    }

    private static int bucketFor(int width, int height) {
        for (int i = 0; i < BUCKETS.size(); i++) {
            Bucket bucket = BUCKETS.get(i);

            if (bucket.width == width && bucket.height == height) {
                return i;
            }
        }

        BUCKETS.add(new Bucket(width, height));

        return BUCKETS.size() - 1;
    }

    private static boolean copy(int texture, Bucket bucket, int layer) {
        if (framebuffer == 0) {
            framebuffer = GL30C.glGenFramebuffers();
        }

        int previousRead = GL11.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);

        GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, framebuffer);
        GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);

        boolean complete = GL30C.glCheckFramebufferStatus(GL30C.GL_READ_FRAMEBUFFER) == GL30C.GL_FRAMEBUFFER_COMPLETE;

        if (complete) {
            GL11.glBindTexture(TARGET, bucket.texture);
            GL12.glCopyTexSubImage3D(TARGET, 0, 0, 0, layer, 0, 0, bucket.width, bucket.height);
            GL11.glBindTexture(TARGET, 0);
        }

        GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
        GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, previousRead);

        return complete;
    }

    private static class Bucket {
        final int width;
        final int height;
        final int texture;
        final int[] owners;
        final int[] lastUsed;

        Bucket(int width, int height) {
            this.width = width;
            this.height = height;

            int layers = (int) Math.max(MIN_LAYERS, Math.min(MAX_LAYERS, BUCKET_BYTES / ((long) width * height * 4L)));

            this.owners = new int[layers];
            this.lastUsed = new int[layers];
            Arrays.fill(this.lastUsed, Integer.MIN_VALUE);

            this.texture = GL11.glGenTextures();
            GL11.glBindTexture(TARGET, this.texture);
            GL12.glTexImage3D(TARGET, 0, GL11.GL_RGBA8, width, height, layers, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, 0L);
            GL11.glTexParameteri(TARGET, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(TARGET, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(TARGET, GL12.GL_TEXTURE_MAX_LEVEL, 0);
            GL11.glBindTexture(TARGET, 0);
        }

        int allocate() {
            int oldest = -1;

            for (int i = 0; i < this.owners.length; i++) {
                if (this.owners[i] == 0) {
                    return i;
                }

                if (this.lastUsed[i] < frame - 1 && (oldest < 0 || this.lastUsed[i] < this.lastUsed[oldest])) {
                    oldest = i;
                }
            }

            return oldest;
        }
    }
}
