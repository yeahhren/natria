package net.caffeinemc.mods.sodium.client.metal;

import org.lwjgl.opengl.ARBSync;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30C;

public class MetalSurface {
    public static final int FREE = 0;
    public static final int RENDERING = 1;
    public static final int SUBMITTED = 2;
    public static final int READY = 3;
    public static final int PRESENTING = 4;

    private static final int GL_TEXTURE_RECTANGLE = 0x84F5;
    private static final int GL_BGRA = 0x80E1;
    private static final int GL_UNSIGNED_INT_8_8_8_8_REV = 0x8367;
    private static final int GL_DEPTH24_STENCIL8 = 0x88F0;
    private static final int GL_DEPTH_STENCIL_ATTACHMENT = 0x821A;

    private static final int MTL_PIXEL_FORMAT_BGRA8 = 80;
    private static final int MTL_TEXTURE_USAGE_SHADER_READ = 1;

    public final int width;
    public final int height;

    public volatile int state = FREE;
    public long fence;

    private long surface;
    private int texture;
    private int depthStencil;
    public int framebuffer;
    public long metalTexture;

    public MetalSurface(long device, int width, int height) {
        this.width = width;
        this.height = height;

        try {
            this.surface = MacNative.createSurface(width, height);
            this.createGlTarget();
            this.createMetalTexture(device);
        } catch (RuntimeException e) {
            this.destroy();
            throw e;
        }
    }

    private void createGlTarget() {
        int previousTexture = GL11.glGetInteger(0x84F6);
        int previousFramebuffer = GL11.glGetInteger(GL30C.GL_FRAMEBUFFER_BINDING);
        int previousRenderbuffer = GL11.glGetInteger(GL30C.GL_RENDERBUFFER_BINDING);

        try {
            this.texture = GL11.glGenTextures();
            GL11.glBindTexture(GL_TEXTURE_RECTANGLE, this.texture);

            int error = MacNative.texImageIOSurface2D(MacNative.currentContext(), GL_TEXTURE_RECTANGLE, GL11.GL_RGBA,
                    this.width, this.height, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, this.surface, 0);

            if (error != 0) {
                throw new IllegalStateException("CGLTexImageIOSurface2D failed with error " + error);
            }

            GL11.glTexParameteri(GL_TEXTURE_RECTANGLE, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL_TEXTURE_RECTANGLE, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);

            this.depthStencil = GL30C.glGenRenderbuffers();
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, this.depthStencil);
            GL30C.glRenderbufferStorage(GL30C.GL_RENDERBUFFER, GL_DEPTH24_STENCIL8, this.width, this.height);

            this.framebuffer = GL30C.glGenFramebuffers();
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, this.framebuffer);
            GL30C.glFramebufferTexture2D(GL30C.GL_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL_TEXTURE_RECTANGLE, this.texture, 0);
            GL30C.glFramebufferRenderbuffer(GL30C.GL_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL30C.GL_RENDERBUFFER, this.depthStencil);

            int status = GL30C.glCheckFramebufferStatus(GL30C.GL_FRAMEBUFFER);

            if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("IOSurface framebuffer is incomplete: 0x" + Integer.toHexString(status));
            }
        } finally {
            GL11.glBindTexture(GL_TEXTURE_RECTANGLE, previousTexture);
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, previousRenderbuffer);
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, previousFramebuffer);
        }
    }

    private void createMetalTexture(long device) {
        long descriptor = ObjC.send(ObjC.cls("MTLTextureDescriptor"), "texture2DDescriptorWithPixelFormat:width:height:mipmapped:",
                MTL_PIXEL_FORMAT_BGRA8, this.width, this.height, 0L);
        ObjC.call(descriptor, "setUsage:", MTL_TEXTURE_USAGE_SHADER_READ);

        this.metalTexture = ObjC.send(device, "newTextureWithDescriptor:iosurface:plane:", descriptor, this.surface, 0L);

        if (this.metalTexture == 0L) {
            throw new IllegalStateException("Failed to wrap IOSurface in a Metal texture");
        }
    }

    public void deleteFence() {
        if (this.fence != 0L) {
            ARBSync.glDeleteSync(this.fence);
            this.fence = 0L;
        }
    }

    public void destroy() {
        this.deleteFence();

        if (this.framebuffer != 0) {
            GL30C.glDeleteFramebuffers(this.framebuffer);
            this.framebuffer = 0;
        }

        if (this.depthStencil != 0) {
            GL30C.glDeleteRenderbuffers(this.depthStencil);
            this.depthStencil = 0;
        }

        if (this.texture != 0) {
            GL11.glDeleteTextures(this.texture);
            this.texture = 0;
        }

        if (this.metalTexture != 0L) {
            ObjC.release(this.metalTexture);
            this.metalTexture = 0L;
        }

        if (this.surface != 0L) {
            MacNative.release(this.surface);
            this.surface = 0L;
        }
    }
}
