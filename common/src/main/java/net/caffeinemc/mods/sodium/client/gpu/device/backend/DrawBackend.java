package net.caffeinemc.mods.sodium.client.gpu.device.backend;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuBackend;

public enum DrawBackend {
    OPENGL;

    public static final DrawBackend BACKEND = chooseBackend();

    private static DrawBackend chooseBackend() {
        return DrawBackend.OPENGL;
    }

    public String getName() {
        return switch (this) {
            case OPENGL -> RenderSystem.getDevice().getBackend() == GpuBackend.GL33 ? "gl_multidraw (sodium)" : "gl21_multidraw (sodium)";
        };
    }
}
