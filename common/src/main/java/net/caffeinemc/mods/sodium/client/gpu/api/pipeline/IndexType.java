package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import org.lwjgl.opengl.GL11C;

public enum IndexType {
    SHORT(2, GL11C.GL_UNSIGNED_SHORT),
    INT(4, GL11C.GL_UNSIGNED_INT);

    public final int bytes;
    public final int glType;

    IndexType(int bytes, int glType) {
        this.bytes = bytes;
        this.glType = glType;
    }
}
