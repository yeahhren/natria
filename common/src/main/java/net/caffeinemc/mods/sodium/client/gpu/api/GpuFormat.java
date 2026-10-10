package net.caffeinemc.mods.sodium.client.gpu.api;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;

public enum GpuFormat {
    R8_UNORM(1, GL11C.GL_UNSIGNED_BYTE, true, false, 1),
    RG8_UINT(2, GL11C.GL_UNSIGNED_BYTE, false, true, 2),
    RG8_USCALED(2, GL11C.GL_UNSIGNED_BYTE, false, false, 2),
    RGBA8_UNORM(4, GL11C.GL_UNSIGNED_BYTE, true, false, 4),
    RGBA8_UINT(4, GL11C.GL_UNSIGNED_BYTE, false, true, 4),
    RGBA8_USCALED(4, GL11C.GL_UNSIGNED_BYTE, false, false, 4),
    RG16_UINT(2, GL11C.GL_UNSIGNED_SHORT, false, true, 4),
    RG16_USCALED(2, GL11C.GL_UNSIGNED_SHORT, false, false, 4),
    RGB16_USCALED(3, GL11C.GL_UNSIGNED_SHORT, false, false, 6),
    RGBA16_USCALED(4, GL11C.GL_UNSIGNED_SHORT, false, false, 8),
    R32_SINT(1, GL11C.GL_INT, false, true, 4),
    R32_UINT(1, GL11C.GL_UNSIGNED_INT, false, true, 4),
    RG32_UINT(2, GL11C.GL_UNSIGNED_INT, false, true, 8),
    R32_FLOAT(1, GL11C.GL_FLOAT, false, false, 4),
    RG32_FLOAT(2, GL11C.GL_FLOAT, false, false, 8),
    RGB32_FLOAT(3, GL11C.GL_FLOAT, false, false, 12),
    RGBA32_FLOAT(4, GL11C.GL_FLOAT, false, false, 16),
    RGBA16_FLOAT(4, GL30C.GL_HALF_FLOAT, false, false, 8);

    private final int components;
    private final int glType;
    private final boolean normalized;
    private final boolean integer;
    private final int size;

    GpuFormat(int components, int glType, boolean normalized, boolean integer, int size) {
        this.components = components;
        this.glType = glType;
        this.normalized = normalized;
        this.integer = integer;
        this.size = size;
    }

    public int components() {
        return this.components;
    }

    public int glType() {
        return this.glType;
    }

    public boolean normalized() {
        return this.normalized;
    }

    public boolean integer() {
        return this.integer;
    }

    public int pixelSize() {
        return this.size;
    }
}
