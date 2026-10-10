package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import org.joml.Vector3f;

public class GlStateRecord {
    private static final int UNITS = 8;

    private boolean alphaTest;
    private int alphaFunc;
    private float alphaRef;
    private boolean lighting;
    private final boolean[] lights = new boolean[8];
    private boolean colorMaterial;
    private boolean blend;
    private int blendSrcRgb;
    private int blendDstRgb;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private boolean depthTest;
    private boolean depthMask;
    private int depthFunc;
    private boolean fog;
    private boolean cull;
    private int cullMode;
    private boolean polygonOffset;
    private float polygonOffsetFactor;
    private float polygonOffsetUnits;
    private boolean normalize;
    private boolean rescaleNormal;
    private int shadeModel;
    private boolean maskR;
    private boolean maskG;
    private boolean maskB;
    private boolean maskA;
    private float red;
    private float green;
    private float blue;
    private float alpha;
    private int activeTexture;
    private final boolean[] textureEnabled = new boolean[UNITS];
    private final int[] textureBinding = new int[UNITS];

    private boolean lightsValid;
    private final Vector3f light0 = new Vector3f();
    private final Vector3f light1 = new Vector3f();
    private float normalX;
    private float normalY;
    private float normalZ;
    private boolean overlay;
    private int overlayColor;
    private int lastVertexColor;

    public void capture() {
        this.alphaTest = GlStateManager.ALPHA_TEST.state.enabled;
        this.alphaFunc = GlStateManager.ALPHA_TEST.func;
        this.alphaRef = GlStateManager.ALPHA_TEST.ref;
        this.lighting = GlStateManager.LIGHTING.enabled;

        for (int i = 0; i < this.lights.length; i++) {
            this.lights[i] = GlStateManager.LIGHT_STATES[i].enabled;
        }

        this.colorMaterial = GlStateManager.COLOR_MATERIAL.state.enabled;
        this.blend = GlStateManager.BLEND.state.enabled;
        this.blendSrcRgb = GlStateManager.BLEND.sfactorRGB;
        this.blendDstRgb = GlStateManager.BLEND.dfactorRGB;
        this.blendSrcAlpha = GlStateManager.BLEND.sfactorAlpha;
        this.blendDstAlpha = GlStateManager.BLEND.dfactorAlpha;
        this.depthTest = GlStateManager.DEPTH.state.enabled;
        this.depthMask = GlStateManager.DEPTH.mask;
        this.depthFunc = GlStateManager.DEPTH.func;
        this.fog = GlStateManager.FOG.state.enabled;
        this.cull = GlStateManager.CULL.state.enabled;
        this.cullMode = GlStateManager.CULL.mode;
        this.polygonOffset = GlStateManager.POLYGON_OFFSET.fill.enabled;
        this.polygonOffsetFactor = GlStateManager.POLYGON_OFFSET.factor;
        this.polygonOffsetUnits = GlStateManager.POLYGON_OFFSET.units;
        this.normalize = GlStateManager.NORMALIZE.enabled;
        this.rescaleNormal = GlStateManager.RESCALE_NORMAL.enabled;
        this.shadeModel = GlStateManager.shadeModel;
        this.maskR = GlStateManager.COLOR_MASK.r;
        this.maskG = GlStateManager.COLOR_MASK.g;
        this.maskB = GlStateManager.COLOR_MASK.b;
        this.maskA = GlStateManager.COLOR_MASK.a;
        this.red = GlStateManager.COLOR.r;
        this.green = GlStateManager.COLOR.g;
        this.blue = GlStateManager.COLOR.b;
        this.alpha = GlStateManager.COLOR.a;
        this.activeTexture = GlStateManager.texture;

        for (int i = 0; i < UNITS; i++) {
            this.textureEnabled[i] = GlStateManager.TEXTURES[i].state.enabled;
            this.textureBinding[i] = GlStateManager.TEXTURES[i].texture;
        }

        this.lightsValid = CaptureFixedFunction.lightsValid;
        this.light0.set(CaptureFixedFunction.LIGHT_0_EYE);
        this.light1.set(CaptureFixedFunction.LIGHT_1_EYE);
        this.normalX = CaptureFixedFunction.normalX;
        this.normalY = CaptureFixedFunction.normalY;
        this.normalZ = CaptureFixedFunction.normalZ;
        this.overlay = CaptureFixedFunction.overlayActive;
        this.overlayColor = CaptureFixedFunction.overlayColor;
        this.lastVertexColor = CaptureFixedFunction.lastVertexColor;
    }

    public void apply() {
        GlStateManager.ALPHA_TEST.state.setEnabled(this.alphaTest);
        GlStateManager.alphaFunc(this.alphaFunc, this.alphaRef);
        GlStateManager.LIGHTING.setEnabled(this.lighting);

        for (int i = 0; i < this.lights.length; i++) {
            GlStateManager.LIGHT_STATES[i].setEnabled(this.lights[i]);
        }

        GlStateManager.COLOR_MATERIAL.state.setEnabled(this.colorMaterial);
        GlStateManager.BLEND.state.setEnabled(this.blend);
        GlStateManager.blendFuncSeparate(this.blendSrcRgb, this.blendDstRgb, this.blendSrcAlpha, this.blendDstAlpha);
        GlStateManager.DEPTH.state.setEnabled(this.depthTest);
        GlStateManager.depthMask(this.depthMask);
        GlStateManager.depthFunc(this.depthFunc);
        GlStateManager.FOG.state.setEnabled(this.fog);
        GlStateManager.CULL.state.setEnabled(this.cull);
        GlStateManager.cullFace(this.cullMode);
        GlStateManager.POLYGON_OFFSET.fill.setEnabled(this.polygonOffset);
        GlStateManager.polygonOffset(this.polygonOffsetFactor, this.polygonOffsetUnits);
        GlStateManager.NORMALIZE.setEnabled(this.normalize);
        GlStateManager.RESCALE_NORMAL.setEnabled(this.rescaleNormal);
        GlStateManager.shadeModel(this.shadeModel);
        GlStateManager.colorMask(this.maskR, this.maskG, this.maskB, this.maskA);

        for (int i = UNITS - 1; i >= 0; i--) {
            GlStateManager.activeTexture(GLX.GL_TEXTURE0 + i);
            GlStateManager.TEXTURES[i].state.setEnabled(this.textureEnabled[i]);
            GlStateManager.bindTexture(this.textureBinding[i]);
        }

        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + this.activeTexture);

        if (this.red < 0.0F) {
            GlStateManager.clearColor();
        } else {
            GlStateManager.color4f(this.red, this.green, this.blue, this.alpha);
        }

        CaptureFixedFunction.lightsValid = this.lightsValid;
        CaptureFixedFunction.LIGHT_0_EYE.set(this.light0);
        CaptureFixedFunction.LIGHT_1_EYE.set(this.light1);
        CaptureFixedFunction.lightsVersion++;
        CaptureFixedFunction.setNormal(this.normalX, this.normalY, this.normalZ);

        if (this.overlay) {
            CaptureFixedFunction.overlayActive = true;
            CaptureFixedFunction.overlayColor = this.overlayColor;
        } else {
            CaptureFixedFunction.clearOverlay();
        }

        CaptureFixedFunction.lastVertexColor = this.lastVertexColor;
    }
}
