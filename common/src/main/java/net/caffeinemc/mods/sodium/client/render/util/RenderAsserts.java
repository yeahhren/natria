package net.caffeinemc.mods.sodium.client.render.util;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;

public class RenderAsserts {
    /**
     * Checks that the thread calling this function is the main render thread. This is useful for ensuring that OpenGL
     * APIs are not accessed from off-thread incorrectly, which is known to cause severe issues.
     *
     * @throws IllegalStateException If the current thread is not the main render thread
     */
    public static void validateCurrentThread() {
        if (!RenderSystem.isOnRenderThread()) {
            throw new IllegalStateException("Tried to access render state from outside the main render thread! " +
                    "This was very likely caused by another misbehaving mod -- make sure to examine the stack trace below.");
        }
    }
}
