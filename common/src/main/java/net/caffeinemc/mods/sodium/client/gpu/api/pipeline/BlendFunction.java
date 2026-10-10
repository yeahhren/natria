package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;

public record BlendFunction(int srcColor, int dstColor, int srcAlpha, int dstAlpha, int colorEquation, int alphaEquation) {
    public static final BlendFunction TRANSLUCENT = new BlendFunction(GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA);
    public static final BlendFunction ADDITIVE = new BlendFunction(GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE);
    public static final BlendFunction PREMULTIPLIED = new BlendFunction(GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA);
    public static final BlendFunction MAX = new BlendFunction(GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE, GL14C.GL_MAX, GL14C.GL_MAX);

    public BlendFunction(int srcColor, int dstColor, int srcAlpha, int dstAlpha) {
        this(srcColor, dstColor, srcAlpha, dstAlpha, GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
    }

    public boolean hasCustomEquation() {
        return this.colorEquation != GL14C.GL_FUNC_ADD || this.alphaEquation != GL14C.GL_FUNC_ADD;
    }
}
