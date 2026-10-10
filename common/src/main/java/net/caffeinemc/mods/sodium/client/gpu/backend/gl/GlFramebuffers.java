package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;

public class GlFramebuffers {
    public static void bind(GlCaps caps, int framebuffer) {
        if (caps.arbFramebufferObject) {
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, framebuffer);
        } else {
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, framebuffer);
        }
    }

    public static int current() {
        return GL11C.glGetInteger(GL30C.GL_FRAMEBUFFER_BINDING);
    }

    public static int create(GlCaps caps, int[] colorTextures, int depthRenderbuffer) {
        int previous = current();
        int framebuffer;

        if (caps.arbFramebufferObject) {
            framebuffer = GL30C.glGenFramebuffers();
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, framebuffer);

            for (int i = 0; i < colorTextures.length; i++) {
                GL30C.glFramebufferTexture2D(GL30C.GL_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0 + i, GL11C.GL_TEXTURE_2D, colorTextures[i], 0);
            }

            GL30C.glFramebufferRenderbuffer(GL30C.GL_FRAMEBUFFER, GL30C.GL_DEPTH_ATTACHMENT, GL30C.GL_RENDERBUFFER, depthRenderbuffer);
        } else {
            framebuffer = EXTFramebufferObject.glGenFramebuffersEXT();
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, framebuffer);

            for (int i = 0; i < colorTextures.length; i++) {
                EXTFramebufferObject.glFramebufferTexture2DEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, EXTFramebufferObject.GL_COLOR_ATTACHMENT0_EXT + i, GL11C.GL_TEXTURE_2D, colorTextures[i], 0);
            }

            EXTFramebufferObject.glFramebufferRenderbufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, EXTFramebufferObject.GL_DEPTH_ATTACHMENT_EXT, EXTFramebufferObject.GL_RENDERBUFFER_EXT, depthRenderbuffer);
        }

        int[] drawBuffers = new int[colorTextures.length];

        for (int i = 0; i < drawBuffers.length; i++) {
            drawBuffers[i] = GL30C.GL_COLOR_ATTACHMENT0 + i;
        }

        GL20C.glDrawBuffers(drawBuffers);

        int status = caps.arbFramebufferObject ? GL30C.glCheckFramebufferStatus(GL30C.GL_FRAMEBUFFER) : EXTFramebufferObject.glCheckFramebufferStatusEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT);

        bind(caps, previous);

        if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) {
            delete(caps, framebuffer);
            throw new IllegalStateException("Framebuffer is incomplete (status 0x" + Integer.toHexString(status) + ")");
        }

        return framebuffer;
    }

    public static void delete(GlCaps caps, int framebuffer) {
        if (caps.arbFramebufferObject) {
            GL30C.glDeleteFramebuffers(framebuffer);
        } else {
            EXTFramebufferObject.glDeleteFramebuffersEXT(framebuffer);
        }
    }
}
