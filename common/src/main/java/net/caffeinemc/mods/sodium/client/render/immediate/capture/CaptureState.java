package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.opengl.GL11;

public class CaptureState {
    public static final int BLEND_STANDARD_SRC = GL11.GL_SRC_ALPHA;
    public static final int BLEND_STANDARD_DST = GL11.GL_ONE_MINUS_SRC_ALPHA;

    public boolean lines;
    public float lineWidth;

    public int texture;
    public int textureFilter;
    public int lightmap;

    public int blendSrc;
    public int blendDst;

    public boolean depthTest;
    public int depthFunc;
    public boolean depthMask;

    public boolean cull;
    public int cullMode;

    public int colorMask;

    public boolean polygonOffset;
    public float polygonOffsetFactor;
    public float polygonOffsetUnits;

    public int fogMode;
    public float fogStart;
    public float fogEnd;
    public float fogDensity;
    public float fogRed;
    public float fogGreen;
    public float fogBlue;

    public int projectionVersion;

    public boolean forceOpaque;
    public boolean premultiplied;
    public boolean textured;
    public boolean lightmapped;
    public boolean overlay;
    public float alphaRef;
    public boolean lighting;
    public boolean normalize;
    public boolean flatShading;
    public boolean opaque;

    public boolean evaluate(boolean lines) {
        if (GlStateManager.COLOR_LOGIC.state.enabled) {
            return false;
        }

        GlStateManager.TexGen texGen = GlStateManager.TEX_GEN;

        if (texGen.s.state.enabled || texGen.t.state.enabled || texGen.r.state.enabled || texGen.q.state.enabled) {
            return false;
        }

        GlStateManager.Texture[] units = GlStateManager.TEXTURES;
        this.overlay = CaptureFixedFunction.overlayActive;

        if (units[2].state.enabled && !this.overlay) {
            return false;
        }

        for (int i = 3; i < units.length; i++) {
            if (units[i].state.enabled) {
                return false;
            }
        }

        this.lighting = GlStateManager.LIGHTING.enabled;

        if (this.lighting) {
            if (!CaptureFixedFunction.lightsValid || !GlStateManager.COLOR_MATERIAL.state.enabled
                    || GlStateManager.COLOR_MATERIAL.mode != GL11.GL_AMBIENT_AND_DIFFUSE) {
                return false;
            }

            for (int i = 2; i < GlStateManager.LIGHT_STATES.length; i++) {
                if (GlStateManager.LIGHT_STATES[i].enabled) {
                    return false;
                }
            }
        }

        if (GlStateManager.ALPHA_TEST.state.enabled) {
            int func = GlStateManager.ALPHA_TEST.func;

            if (func == GL11.GL_GREATER) {
                this.alphaRef = GlStateManager.ALPHA_TEST.ref;
            } else if (func == GL11.GL_ALWAYS) {
                this.alphaRef = -1.0F;
            } else {
                return false;
            }
        } else {
            this.alphaRef = -1.0F;
        }

        this.lines = lines;
        this.lineWidth = lines ? CaptureFixedFunction.lineWidth : 0.0F;

        this.textured = units[0].state.enabled;
        this.texture = this.textured ? units[0].texture : -1;
        this.textureFilter = this.textured ? CaptureFixedFunction.getTextureFilter(this.texture) : -1;

        this.lightmapped = units[1].state.enabled;
        this.lightmap = this.lightmapped ? units[1].texture : -1;

        GlStateManager.Blend blend = GlStateManager.BLEND;

        if (blend.state.enabled) {
            this.blendSrc = blend.sfactorRGB;
            this.blendDst = blend.dfactorRGB;
            this.forceOpaque = false;
        } else {
            this.blendSrc = BLEND_STANDARD_SRC;
            this.blendDst = BLEND_STANDARD_DST;
            this.forceOpaque = true;
        }

        GlStateManager.Depth depth = GlStateManager.DEPTH;
        this.depthTest = depth.state.enabled;
        this.depthFunc = this.depthTest ? depth.func : 0;
        this.depthMask = depth.mask;

        GlStateManager.Cull cull = GlStateManager.CULL;
        this.cull = cull.state.enabled && !lines;
        this.cullMode = this.cull ? cull.mode : 0;

        GlStateManager.ColorMask mask = GlStateManager.COLOR_MASK;
        this.colorMask = (mask.r ? 1 : 0) | (mask.g ? 2 : 0) | (mask.b ? 4 : 0) | (mask.a ? 8 : 0);

        GlStateManager.PolygonOffset offset = GlStateManager.POLYGON_OFFSET;
        this.polygonOffset = !lines && offset.fill.enabled;
        this.polygonOffsetFactor = this.polygonOffset ? offset.factor : 0.0F;
        this.polygonOffsetUnits = this.polygonOffset ? offset.units : 0.0F;

        GlStateManager.Fog fog = GlStateManager.FOG;

        if (fog.state.enabled) {
            this.fogMode = fog.mode;
            this.fogStart = fog.start;
            this.fogEnd = fog.end;
            this.fogDensity = fog.density;
            this.fogRed = CaptureFixedFunction.fogRed;
            this.fogGreen = CaptureFixedFunction.fogGreen;
            this.fogBlue = CaptureFixedFunction.fogBlue;
        } else {
            this.fogMode = 0;
            this.fogStart = 0.0F;
            this.fogEnd = 0.0F;
            this.fogDensity = 0.0F;
            this.fogRed = 0.0F;
            this.fogGreen = 0.0F;
            this.fogBlue = 0.0F;
        }

        this.projectionVersion = CaptureMatrices.PROJECTION.version();
        this.premultiplied = false;
        this.normalize = GlStateManager.NORMALIZE.enabled || GlStateManager.RESCALE_NORMAL.enabled;
        this.flatShading = GlStateManager.shadeModel == GL11.GL_FLAT;

        this.opaque = this.forceOpaque && this.depthTest && this.depthMask && this.colorMask == 15
                && (this.depthFunc == GL11.GL_LEQUAL || this.depthFunc == GL11.GL_LESS);

        return true;
    }

    public void copyKeyFrom(CaptureState other) {
        this.lines = other.lines;
        this.lineWidth = other.lineWidth;
        this.texture = other.texture;
        this.textureFilter = other.textureFilter;
        this.lightmap = other.lightmap;
        this.blendSrc = other.blendSrc;
        this.blendDst = other.blendDst;
        this.depthTest = other.depthTest;
        this.depthFunc = other.depthFunc;
        this.depthMask = other.depthMask;
        this.cull = other.cull;
        this.cullMode = other.cullMode;
        this.colorMask = other.colorMask;
        this.polygonOffset = other.polygonOffset;
        this.polygonOffsetFactor = other.polygonOffsetFactor;
        this.polygonOffsetUnits = other.polygonOffsetUnits;
        this.fogMode = other.fogMode;
        this.fogStart = other.fogStart;
        this.fogEnd = other.fogEnd;
        this.fogDensity = other.fogDensity;
        this.fogRed = other.fogRed;
        this.fogGreen = other.fogGreen;
        this.fogBlue = other.fogBlue;
        this.projectionVersion = other.projectionVersion;
    }

    public boolean isCompatible(CaptureState draw) {
        if (this.lightmap != -1 && draw.lightmap != -1 && this.lightmap != draw.lightmap) {
            return false;
        }

        return this.lines == draw.lines
                && this.lineWidth == draw.lineWidth
                && this.blendSrc == draw.blendSrc
                && this.blendDst == draw.blendDst
                && this.depthTest == draw.depthTest
                && this.depthFunc == draw.depthFunc
                && this.depthMask == draw.depthMask
                && this.cull == draw.cull
                && this.cullMode == draw.cullMode
                && this.colorMask == draw.colorMask
                && this.polygonOffset == draw.polygonOffset
                && this.polygonOffsetFactor == draw.polygonOffsetFactor
                && this.polygonOffsetUnits == draw.polygonOffsetUnits
                && this.fogMode == draw.fogMode
                && this.fogStart == draw.fogStart
                && this.fogEnd == draw.fogEnd
                && this.fogDensity == draw.fogDensity
                && this.fogRed == draw.fogRed
                && this.fogGreen == draw.fogGreen
                && this.fogBlue == draw.fogBlue;
    }

    public void absorb(CaptureState draw) {
        if (this.lightmap == -1 && draw.lightmap != -1) {
            this.lightmap = draw.lightmap;
        }
    }
}
