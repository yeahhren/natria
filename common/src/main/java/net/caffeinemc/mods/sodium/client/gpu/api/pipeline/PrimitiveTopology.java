package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import org.lwjgl.opengl.GL11C;

public enum PrimitiveTopology {
    POINTS(GL11C.GL_POINTS),
    LINES(GL11C.GL_LINES),
    TRIANGLES(GL11C.GL_TRIANGLES),
    TRIANGLE_STRIP(GL11C.GL_TRIANGLE_STRIP),
    QUADS(GL11C.GL_TRIANGLES);

    public final int glMode;

    PrimitiveTopology(int glMode) {
        this.glMode = glMode;
    }
}
