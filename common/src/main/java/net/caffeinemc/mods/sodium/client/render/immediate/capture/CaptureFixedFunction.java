package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.render.platform.GLX;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.nio.FloatBuffer;

public class CaptureFixedFunction {
    private static final Vector3f LIGHT_0 = new Vector3f(0.2F, 1.0F, -0.7F).normalize();
    private static final Vector3f LIGHT_1 = new Vector3f(-0.2F, 1.0F, 0.7F).normalize();

    private static final FloatBuffer SCRATCH = BufferUtils.createFloatBuffer(16);

    public static float normalX;
    public static float normalY;
    public static float normalZ = 1.0F;

    public static float lightU;
    public static float lightV;
    private static boolean lightCoordGlDirty;

    public static boolean lightsValid;
    public static int lightsVersion;
    public static final Vector3f LIGHT_0_EYE = new Vector3f();
    public static final Vector3f LIGHT_1_EYE = new Vector3f();

    private static final java.util.ArrayDeque<float[]> LIGHT_STACK = new java.util.ArrayDeque<>();

    public static boolean overlayActive;
    public static int overlayColor;

    public static float lineWidth = 1.0F;

    public static float fogRed;
    public static float fogGreen;
    public static float fogBlue;

    public static int lastVertexColor = 0xFFFFFFFF;

    private static final Int2IntOpenHashMap TEXTURE_FILTERS = new Int2IntOpenHashMap();

    static {
        TEXTURE_FILTERS.defaultReturnValue(-1);
    }

    public static void setNormal(float x, float y, float z) {
        normalX = x;
        normalY = y;
        normalZ = z;
    }

    public static void setLightCoord(float u, float v, boolean suppressed) {
        lightU = u;
        lightV = v;
        lightCoordGlDirty |= suppressed;
    }

    public static void syncToGl() {
        if (lightCoordGlDirty) {
            GL13.glMultiTexCoord2f(GLX.GL_TEXTURE1, lightU, lightV);
            lightCoordGlDirty = false;
        }
    }

    public static void updateLights(boolean captureActive) {
        Matrix4f modelView;

        if (captureActive) {
            modelView = CaptureMatrices.MODELVIEW.top();
        } else {
            SCRATCH.clear();
            GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, SCRATCH);
            modelView = new Matrix4f().set(SCRATCH);
        }

        modelView.transformDirection(LIGHT_0, LIGHT_0_EYE).normalize();
        modelView.transformDirection(LIGHT_1, LIGHT_1_EYE).normalize();
        lightsValid = true;
        lightsVersion++;
    }

    public static void pushLights() {
        LIGHT_STACK.push(new float[] {
                lightsValid ? 1.0F : 0.0F,
                LIGHT_0_EYE.x, LIGHT_0_EYE.y, LIGHT_0_EYE.z,
                LIGHT_1_EYE.x, LIGHT_1_EYE.y, LIGHT_1_EYE.z
        });
    }

    public static void popLights() {
        float[] saved = LIGHT_STACK.poll();

        if (saved == null) {
            return;
        }

        lightsValid = saved[0] != 0.0F;
        LIGHT_0_EYE.set(saved[1], saved[2], saved[3]);
        LIGHT_1_EYE.set(saved[4], saved[5], saved[6]);
        lightsVersion++;
    }

    public static void setOverlay(float r, float g, float b, float weight) {
        overlayActive = true;
        overlayColor = pack(r, g, b, weight);
    }

    public static void clearOverlay() {
        overlayActive = false;
    }

    public static void setFogColor(FloatBuffer color) {
        int position = color.position();
        fogRed = color.get(position);
        fogGreen = color.get(position + 1);
        fogBlue = color.get(position + 2);
    }

    public static void setTextureFilter(int texture, boolean blur, boolean mipmap) {
        TEXTURE_FILTERS.put(texture, (blur ? 1 : 0) | (mipmap ? 2 : 0));
    }

    public static int getTextureFilter(int texture) {
        return TEXTURE_FILTERS.get(texture);
    }

    public static void forgetTexture(int texture) {
        TEXTURE_FILTERS.remove(texture);
    }

    public static int pack(float r, float g, float b, float a) {
        return (clampByte(r)) | (clampByte(g) << 8) | (clampByte(b) << 16) | (clampByte(a) << 24);
    }

    private static int clampByte(float value) {
        int i = (int) (value * 255.0F);
        return i < 0 ? 0 : Math.min(i, 255);
    }
}
