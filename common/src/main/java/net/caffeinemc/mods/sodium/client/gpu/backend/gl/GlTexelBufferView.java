package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL31C;

public class GlTexelBufferView {
    private final int texture;
    private final int internalFormat;

    private GlTexelBufferView(int texture, int internalFormat) {
        this.texture = texture;
        this.internalFormat = internalFormat;
    }

    static GlTexelBufferView create(int buffer, int internalFormat) {
        int texture = GL11C.glGenTextures();
        GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, texture);
        GL31C.glTexBuffer(GL31C.GL_TEXTURE_BUFFER, internalFormat, buffer);
        GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, 0);

        return new GlTexelBufferView(texture, internalFormat);
    }

    public int texture() {
        return this.texture;
    }

    public int internalFormat() {
        return this.internalFormat;
    }

    void delete() {
        GL11C.glDeleteTextures(this.texture);
    }
}
