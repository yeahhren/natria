package net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment;

import org.lwjgl.opengl.Display;

public class RetainedTiming {
    private static long interval = 1_000_000_000L / 120L;
    private static long checkedAt;

    public static boolean isFresh(long builtAt) {
        long now = System.nanoTime();

        if (now - checkedAt > 1_000_000_000L) {
            checkedAt = now;
            int refresh = Display.getDisplayMode().getFrequency();

            if (refresh <= 0) {
                refresh = 60;
            }

            interval = 1_000_000_000L / (refresh * 2L);
        }

        return now - builtAt < interval;
    }
}
