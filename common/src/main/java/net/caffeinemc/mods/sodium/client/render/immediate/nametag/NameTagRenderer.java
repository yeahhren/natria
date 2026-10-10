package net.caffeinemc.mods.sodium.client.render.immediate.nametag;

import net.caffeinemc.mods.sodium.client.render.immediate.text.BatchedTextRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.text.TextMesh;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureBatch;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureMatrices;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureState;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.Texture;
import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.resource.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

public class NameTagRenderer {
    private static final int BACKGROUND_COLOR = 63 << 24;
    private static final int SEE_THROUGH_ALPHA = 32 << 24;

    private static float cachedYaw = Float.NaN;
    private static float cachedPitch = Float.NaN;
    private static float axisXx, axisXy, axisXz, axisYx, axisYy, axisYz;
    private static final CaptureState BACKGROUND = new CaptureState();
    private static final CaptureState TEXT_BEHIND = new CaptureState();
    private static final CaptureState TEXT_FRONT = new CaptureState();

    private static Identifier lastLocation;
    private static int lastTexture;

    private static float m00, m01, m02, m10, m11, m12, m30, m31, m32;

    public static boolean render(TextRenderer textRenderer, String text, float x, float y, float z, float yaw, float pitch,
                                 float scale, float lift, int offset, boolean sneaking) {
        CaptureState draw = Capturer.evaluateDraw();

        if (draw == null) {
            return false;
        }

        float backgroundAlphaRef = draw.alphaRef;
        boolean depthTest = draw.depthTest;
        int depthFunc = GlStateManager.DEPTH.func;
        boolean lightmapped = draw.lightmapped;
        int alphaFunc = GlStateManager.ALPHA_TEST.func;

        if (alphaFunc != GL11.GL_GREATER && alphaFunc != GL11.GL_ALWAYS) {
            return false;
        }

        float textAlphaRef = alphaFunc == GL11.GL_GREATER ? GlStateManager.ALPHA_TEST.ref : -1.0F;

        BACKGROUND.copyKeyFrom(draw);
        TEXT_BEHIND.copyKeyFrom(draw);
        TEXT_FRONT.copyKeyFrom(draw);

        TextMesh mesh = ((BatchedTextRenderer) textRenderer).sodium$layout(text);

        if (mesh == null) {
            return false;
        }

        if (yaw != cachedYaw || pitch != cachedPitch) {
            cachedYaw = yaw;
            cachedPitch = pitch;

            double a = Math.toRadians(-yaw);
            double b = Math.toRadians(pitch);
            float ca = (float) Math.cos(a);
            float sa = (float) Math.sin(a);
            float cb = (float) Math.cos(b);
            float sb = (float) Math.sin(b);

            axisXx = ca;
            axisXy = 0.0F;
            axisXz = -sa;
            axisYx = sa * sb;
            axisYy = cb;
            axisYz = ca * sb;
        }

        Matrix4f modelView = CaptureMatrices.MODELVIEW.top();
        float v00 = modelView.m00(), v01 = modelView.m01(), v02 = modelView.m02();
        float v10 = modelView.m10(), v11 = modelView.m11(), v12 = modelView.m12();
        float v20 = modelView.m20(), v21 = modelView.m21(), v22 = modelView.m22();

        float lx = -scale * axisXx, ly = -scale * axisXy, lz = -scale * axisXz;
        float ux = -scale * axisYx, uy = -scale * axisYy, uz = -scale * axisYz;

        m00 = v00 * lx + v10 * ly + v20 * lz;
        m01 = v01 * lx + v11 * ly + v21 * lz;
        m02 = v02 * lx + v12 * ly + v22 * lz;
        m10 = v00 * ux + v10 * uy + v20 * uz;
        m11 = v01 * ux + v11 * uy + v21 * uz;
        m12 = v02 * ux + v12 * uy + v22 * uz;
        m30 = v00 * x + v10 * y + v20 * z + modelView.m30() + m10 * lift;
        m31 = v01 * x + v11 * y + v21 * z + modelView.m31() + m11 * lift;
        m32 = v02 * x + v12 * y + v22 * z + modelView.m32() + m12 * lift;

        int light = lightmapped ? Capturer.currentLight() : 0;
        int lightFlag = lightmapped ? 0xFF00 : 0;

        setPass(BACKGROUND, !sneaking ? false : depthTest, depthFunc, false);
        setPass(TEXT_BEHIND, !sneaking ? false : depthTest, depthFunc, sneaking);
        setPass(TEXT_FRONT, true, depthFunc, true);

        int half = mesh.width / 2;
        float left = -half - 1;
        float right = half + 1;
        float top = -1 + offset;
        float bottom = 8 + offset;

        CaptureBatch background = Capturer.deferredBatch(BACKGROUND, 4);
        long pointer = background.reserve(4);
        int flags = lightFlag;

        pointer = vertex(pointer, left, top, 0.0F, 0.0F, BACKGROUND_COLOR, light, backgroundAlphaRef, flags);
        pointer = vertex(pointer, left, bottom, 0.0F, 0.0F, BACKGROUND_COLOR, light, backgroundAlphaRef, flags);
        pointer = vertex(pointer, right, bottom, 0.0F, 0.0F, BACKGROUND_COLOR, light, backgroundAlphaRef, flags);
        vertex(pointer, right, top, 0.0F, 0.0F, BACKGROUND_COLOR, light, backgroundAlphaRef, flags);

        float textX = -mesh.width / 2;
        float textY = offset;

        text(mesh, TEXT_BEHIND, textX, textY, light, lightFlag, textAlphaRef, true);

        if (!sneaking) {
            text(mesh, TEXT_FRONT, textX, textY, light, lightFlag, textAlphaRef, false);
        }

        GlStateManager.enableLighting();
        GlStateManager.depthMask(true);

        if (!sneaking) {
            GlStateManager.enableDepthTest();
        }

        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture();
        GlStateManager.enableAlphaTest();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        CaptureFixedFunction.setNormal(0.0F, 1.0F, 0.0F);

        return true;
    }

    private static void setPass(CaptureState pass, boolean depthTest, int depthFunc, boolean depthMask) {
        pass.depthTest = depthTest;
        pass.depthFunc = depthTest ? depthFunc : 0;
        pass.depthMask = depthMask;
        pass.blendSrc = GL11.GL_SRC_ALPHA;
        pass.blendDst = GL11.GL_ONE_MINUS_SRC_ALPHA;
        pass.texture = -1;
        pass.textureFilter = -1;
    }

    private static void text(TextMesh mesh, CaptureState pass, float offsetX, float offsetY, int light, int lightFlag, float alphaRef, boolean seeThrough) {
        float[] vertices = mesh.vertices;
        int[] colors = mesh.colors;

        for (int segment = 0; segment < mesh.textures.length; segment++) {
            int count = mesh.segmentCounts[segment] & ~3;

            if (count == 0) {
                continue;
            }

            texture(mesh.textures[segment]);
            pass.texture = lastTexture;
            pass.textureFilter = CaptureFixedFunction.getTextureFilter(lastTexture);

            CaptureBatch batch = Capturer.deferredBatch(pass, count);
            int slot = batch.slot(pass);
            int flags = 0xFF | lightFlag | ((slot * 32) << 24);
            long pointer = batch.reserve(count);
            int start = mesh.segmentStarts[segment];

            for (int i = 0; i < count; i++) {
                int index = start + i;
                int source = index * 5;
                int color = colors[index];

                if (seeThrough) {
                    color = (color & 0x00FFFFFF) | SEE_THROUGH_ALPHA;
                }

                pointer = vertex(pointer, vertices[source] + offsetX, vertices[source + 1] + offsetY,
                        vertices[source + 3], vertices[source + 4], color, light, alphaRef, flags);
            }
        }
    }

    private static long vertex(long pointer, float x, float y, float u, float v, int color, int light, float alphaRef, int flags) {
        MemoryUtil.memPutFloat(pointer, m00 * x + m10 * y + m30);
        MemoryUtil.memPutFloat(pointer + 4, m01 * x + m11 * y + m31);
        MemoryUtil.memPutFloat(pointer + 8, m02 * x + m12 * y + m32);
        MemoryUtil.memPutFloat(pointer + 12, u);
        MemoryUtil.memPutFloat(pointer + 16, v);
        MemoryUtil.memPutInt(pointer + 20, color);
        MemoryUtil.memPutInt(pointer + 24, 0);
        MemoryUtil.memPutInt(pointer + 28, light);
        MemoryUtil.memPutFloat(pointer + 32, alphaRef);
        MemoryUtil.memPutInt(pointer + 36, flags);

        return pointer + CaptureBatch.STRIDE;
    }

    private static void texture(Identifier location) {
        if (location == lastLocation) {
            return;
        }

        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        Texture texture = textureManager.get(location);

        if (texture == null) {
            textureManager.bind(location);
            texture = textureManager.get(location);
        }

        lastLocation = location;
        lastTexture = texture.getGlId();
    }

    public static void invalidate() {
        lastLocation = null;
    }
}
