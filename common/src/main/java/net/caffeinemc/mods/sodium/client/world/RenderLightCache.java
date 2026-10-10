package net.caffeinemc.mods.sodium.client.world;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class RenderLightCache {
    private static final int SIZE = 4096;
    private static final int MASK = SIZE - 1;

    public static final Table LIGHT = new Table();
    public static final Table BRIGHTNESS = new Table();
    public static final Table ENTITY_LIGHT = new Table();
    public static final Table ENTITY_BRIGHTNESS = new Table();

    private static boolean active;
    private static int frame = 1;

    public static void begin() {
        active = true;
        frame++;

        if (frame == 0) {
            frame = 1;
        }
    }

    public static void end() {
        active = false;
    }

    public static boolean isActive() {
        return active;
    }

    public static long key(int x, int y, int z) {
        return (((long) x & 0x3FFFFFFL) << 38) | (((long) y & 0xFFFL) << 26) | ((long) z & 0x3FFFFFFL);
    }

    public static int slot(long key) {
        return (int) ((key * 0x9E3779B97F4A7C15L) >>> 52) & MASK;
    }

    public static int entityLightLevel(World world, int x, int y, int z) {
        long key = key(x, y, z);
        int slot = slot(key);

        if (ENTITY_LIGHT.has(key, slot)) {
            return ENTITY_LIGHT.get(slot);
        }

        BlockPos pos = new BlockPos(x, y, z);
        int value = world.isChunkLoaded(pos) ? world.getLightColor(pos, 0) : 0;
        ENTITY_LIGHT.put(key, slot, value);

        return value;
    }

    public static float entityBrightness(World world, int x, int y, int z) {
        long key = key(x, y, z);
        int slot = slot(key);

        if (ENTITY_BRIGHTNESS.has(key, slot)) {
            return Float.intBitsToFloat(ENTITY_BRIGHTNESS.get(slot));
        }

        BlockPos pos = new BlockPos(x, y, z);
        float value = world.isChunkLoaded(pos) ? world.getBrightness(pos) : 0.0F;
        ENTITY_BRIGHTNESS.put(key, slot, Float.floatToRawIntBits(value));

        return value;
    }

    public static class Table {
        private final long[] keys = new long[SIZE];
        private final int[] frames = new int[SIZE];
        private final int[] values = new int[SIZE];

        public boolean has(long key, int slot) {
            return this.frames[slot] == frame && this.keys[slot] == key;
        }

        public int get(int slot) {
            return this.values[slot];
        }

        public void put(long key, int slot, int value) {
            this.keys[slot] = key;
            this.frames[slot] = frame;
            this.values[slot] = value;
        }
    }
}
