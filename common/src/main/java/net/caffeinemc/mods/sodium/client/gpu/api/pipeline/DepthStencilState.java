package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import org.lwjgl.opengl.GL11C;

public record DepthStencilState(int depthFunc, boolean depthWrite, float depthBiasScale, float depthBiasConstant) {
    public static final DepthStencilState DEFAULT = new DepthStencilState(GL11C.GL_LEQUAL, true, 0.0f, 0.0f);
    public static final DepthStencilState NO_WRITE = new DepthStencilState(GL11C.GL_LEQUAL, false, 0.0f, 0.0f);
    public static final DepthStencilState ALWAYS = new DepthStencilState(GL11C.GL_ALWAYS, false, 0.0f, 0.0f);
}
