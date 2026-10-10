package net.caffeinemc.mods.sodium.client.world;

import net.minecraft.util.math.BlockPos;

public class RenderLightCache {
    private static final int SIZE = 4096;
    private static final int MASK = SIZE - 1;

    private static boolean active;
    private static int frame = 1;

    private static final long[] COLOR_KEYS = new long[SIZE];
    private static final int[] COLOR_FRAMES = new int[SIZE];
    private static final int[] COLOR_VALUES = new int[SIZE];

    private static final long[] BRIGHTNESS_KEYS = new long[SIZE];
    private static final int[] BRIGHTNESS_FRAMES = new int[SIZE];
    private static final float[] BRIGHTNESS_VALUES = new float[SIZE];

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

    private static int slot(long key) {
        long hash = key * 0x9E3779B97F4A7C15L;
        return (int) (hash >>> 52) & MASK;
    }

    public static long colorKey(BlockPos pos, int blockLight) {
        return pos.toLong() * 31L + blockLight;
    }

    public static boolean hasColor(long key, int slot) {
        return COLOR_FRAMES[slot] == frame && COLOR_KEYS[slot] == key;
    }

    public static int colorSlot(long key) {
        return slot(key);
    }

    public static int getColor(int slot) {
        return COLOR_VALUES[slot];
    }

    public static void putColor(long key, int slot, int value) {
        COLOR_KEYS[slot] = key;
        COLOR_FRAMES[slot] = frame;
        COLOR_VALUES[slot] = value;
    }

    public static int brightnessSlot(long key) {
        return slot(key);
    }

    public static boolean hasBrightness(long key, int slot) {
        return BRIGHTNESS_FRAMES[slot] == frame && BRIGHTNESS_KEYS[slot] == key;
    }

    public static float getBrightness(int slot) {
        return BRIGHTNESS_VALUES[slot];
    }

    public static void putBrightness(long key, int slot, float value) {
        BRIGHTNESS_KEYS[slot] = key;
        BRIGHTNESS_FRAMES[slot] = frame;
        BRIGHTNESS_VALUES[slot] = value;
    }
}
