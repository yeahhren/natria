package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;

import java.util.Optional;

public record ColorTargetState(Optional<BlendFunction> blendFunction, GpuFormat format, int writeMask) {
    public static final int WRITE_RED = 1;
    public static final int WRITE_GREEN = 2;
    public static final int WRITE_BLUE = 4;
    public static final int WRITE_ALPHA = 8;

    public static final ColorTargetState DEFAULT = new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, 0xFFFFFFFF);

    public boolean writesRed() {
        return (this.writeMask & WRITE_RED) != 0;
    }

    public boolean writesGreen() {
        return (this.writeMask & WRITE_GREEN) != 0;
    }

    public boolean writesBlue() {
        return (this.writeMask & WRITE_BLUE) != 0;
    }

    public boolean writesAlpha() {
        return (this.writeMask & WRITE_ALPHA) != 0;
    }
}
