package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;

public class GlStateSnapshot {
    private static final int MAX_UNITS = 8;

    private boolean alphaTest;
    private boolean blend;
    private int blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha;
    private boolean depthTest;
    private boolean depthMask;
    private int depthFunc;
    private boolean cull;
    private boolean colorR, colorG, colorB, colorA;
    private boolean polygonOffset;
    private float polygonOffsetFactor, polygonOffsetUnits;
    private int activeTexture;
    private final int[] textures = new int[MAX_UNITS];

    public void capture() {
        this.alphaTest = GlStateManager.ALPHA_TEST.state.enabled;
        this.blend = GlStateManager.BLEND.state.enabled;
        this.blendSrcRgb = GlStateManager.BLEND.sfactorRGB;
        this.blendDstRgb = GlStateManager.BLEND.dfactorRGB;
        this.blendSrcAlpha = GlStateManager.BLEND.sfactorAlpha;
        this.blendDstAlpha = GlStateManager.BLEND.dfactorAlpha;
        this.depthTest = GlStateManager.DEPTH.state.enabled;
        this.depthMask = GlStateManager.DEPTH.mask;
        this.depthFunc = GlStateManager.DEPTH.func;
        this.cull = GlStateManager.CULL.state.enabled;
        this.colorR = GlStateManager.COLOR_MASK.r;
        this.colorG = GlStateManager.COLOR_MASK.g;
        this.colorB = GlStateManager.COLOR_MASK.b;
        this.colorA = GlStateManager.COLOR_MASK.a;
        this.polygonOffset = GlStateManager.POLYGON_OFFSET.fill.enabled;
        this.polygonOffsetFactor = GlStateManager.POLYGON_OFFSET.factor;
        this.polygonOffsetUnits = GlStateManager.POLYGON_OFFSET.units;
        this.activeTexture = GlStateManager.texture;

        for (int i = 0; i < MAX_UNITS; i++) {
            this.textures[i] = GlStateManager.TEXTURES[i].texture;
        }
    }

    public void restore(int unitsTouched) {
        setEnabled(GlStateManager.ALPHA_TEST.state, this.alphaTest);
        setEnabled(GlStateManager.BLEND.state, this.blend);
        GlStateManager.blendFuncSeparate(this.blendSrcRgb, this.blendDstRgb, this.blendSrcAlpha, this.blendDstAlpha);
        setEnabled(GlStateManager.DEPTH.state, this.depthTest);
        GlStateManager.depthMask(this.depthMask);
        GlStateManager.depthFunc(this.depthFunc);
        setEnabled(GlStateManager.CULL.state, this.cull);
        GlStateManager.colorMask(this.colorR, this.colorG, this.colorB, this.colorA);
        setEnabled(GlStateManager.POLYGON_OFFSET.fill, this.polygonOffset);
        GlStateManager.polygonOffset(this.polygonOffsetFactor, this.polygonOffsetUnits);

        int units = Math.min(unitsTouched, MAX_UNITS);

        for (int i = units - 1; i >= 0; i--) {
            GlStateManager.activeTexture(GLX.GL_TEXTURE0 + i);
            GlStateManager.bindTexture(this.textures[i]);
        }

        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + this.activeTexture);
    }

    private static void setEnabled(GlStateManager.GlState state, boolean enabled) {
        state.setEnabled(enabled);
    }
}
