package net.caffeinemc.mods.sodium.client.render.oit;

import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderTargetBinding;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuTextureView;
import net.caffeinemc.mods.sodium.client.gpu.backend.gl.GlCaps;
import net.caffeinemc.mods.sodium.client.gpu.backend.gl.GlFramebuffers;
import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL30C;

public class OitTargets {
    private static final float DEPTH_BOUNDS_CLEAR = -Float.MAX_VALUE;

    private final GlCaps caps;
    private final int width;
    private final int height;
    private final int depthRenderbuffer;

    private final int depthBoundsTexture;
    private final int accumulateTexture;
    private final int[] coefficientTextures;

    private final GpuTextureView depthBoundsView;
    private final GpuTextureView accumulateView;
    private final GpuTextureView[] coefficientViews;

    private final Binding depthBoundsTarget;
    private final Binding transmittanceTarget;
    private final Binding accumulateTarget;

    public OitTargets(GlCaps caps, int width, int height, int depthRenderbuffer, int coefficientTargets) {
        this.caps = caps;
        this.width = width;
        this.height = height;
        this.depthRenderbuffer = depthRenderbuffer;

        this.depthBoundsTexture = createTexture(width, height, GL30C.GL_RGBA32F);
        this.accumulateTexture = createTexture(width, height, GL30C.GL_RGBA16F);
        this.coefficientTextures = new int[coefficientTargets];

        for (int i = 0; i < coefficientTargets; i++) {
            this.coefficientTextures[i] = createTexture(width, height, GL30C.GL_RGBA16F);
        }

        this.depthBoundsView = GpuTextureView.of(() -> this.depthBoundsTexture);
        this.accumulateView = GpuTextureView.of(() -> this.accumulateTexture);
        this.coefficientViews = new GpuTextureView[coefficientTargets];

        for (int i = 0; i < coefficientTargets; i++) {
            int texture = this.coefficientTextures[i];
            this.coefficientViews[i] = GpuTextureView.of(() -> texture);
        }

        this.depthBoundsTarget = new Binding(GlFramebuffers.create(caps, new int[] { this.depthBoundsTexture }, depthRenderbuffer), width, height, 1);
        this.transmittanceTarget = new Binding(GlFramebuffers.create(caps, this.coefficientTextures, depthRenderbuffer), width, height, coefficientTargets);
        this.accumulateTarget = new Binding(GlFramebuffers.create(caps, new int[] { this.accumulateTexture }, depthRenderbuffer), width, height, 1);
    }

    private static int createTexture(int width, int height, int internalFormat) {
        int previous = GlStateManager.TEXTURES[GlStateManager.texture].texture;
        int texture = GL11C.glGenTextures();

        GlStateManager.bindTexture(texture);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
        GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL12C.GL_TEXTURE_MAX_LEVEL, 0);
        GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, GL11C.GL_RGBA, GL11C.GL_FLOAT, (java.nio.ByteBuffer) null);
        GlStateManager.bindTexture(previous);

        return texture;
    }

    public boolean matches(int width, int height, int depthRenderbuffer, int coefficientTargets) {
        return this.width == width && this.height == height && this.depthRenderbuffer == depthRenderbuffer && this.coefficientTextures.length == coefficientTargets;
    }

    public void clear() {
        var color = GlStateManager.CLEAR.color;
        int previous = GlFramebuffers.current();

        GlStateManager.colorMask(true, true, true, true);

        GlFramebuffers.bind(this.caps, this.depthBoundsTarget.framebufferId());
        GL11C.glClearColor(DEPTH_BOUNDS_CLEAR, DEPTH_BOUNDS_CLEAR, DEPTH_BOUNDS_CLEAR, DEPTH_BOUNDS_CLEAR);
        GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);

        GL11C.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
        GlFramebuffers.bind(this.caps, this.transmittanceTarget.framebufferId());
        GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);
        GlFramebuffers.bind(this.caps, this.accumulateTarget.framebufferId());
        GL11C.glClear(GL11C.GL_COLOR_BUFFER_BIT);

        GL11C.glClearColor(color.r, color.g, color.b, color.a);
        GlFramebuffers.bind(this.caps, previous);
    }

    public RenderTargetBinding getTarget(OitStage stage) {
        return switch (stage) {
            case DEPTH_BOUNDS -> this.depthBoundsTarget;
            case TRANSMITTANCE -> this.transmittanceTarget;
            case ACCUMULATE -> this.accumulateTarget;
        };
    }

    public GpuTextureView getDepthBoundsView() {
        return this.depthBoundsView;
    }

    public GpuTextureView getAccumulateView() {
        return this.accumulateView;
    }

    public GpuTextureView getCoefficientView(int index) {
        return this.coefficientViews[index];
    }

    public int getCoefficientTargetCount() {
        return this.coefficientViews.length;
    }

    public void delete() {
        GlFramebuffers.delete(this.caps, this.depthBoundsTarget.framebufferId());
        GlFramebuffers.delete(this.caps, this.transmittanceTarget.framebufferId());
        GlFramebuffers.delete(this.caps, this.accumulateTarget.framebufferId());

        GlStateManager.deleteTextures(this.depthBoundsTexture);
        GlStateManager.deleteTextures(this.accumulateTexture);

        for (int texture : this.coefficientTextures) {
            GlStateManager.deleteTextures(texture);
        }
    }

    private record Binding(int framebufferId, int width, int height, int colorAttachmentCount) implements RenderTargetBinding {
    }
}
