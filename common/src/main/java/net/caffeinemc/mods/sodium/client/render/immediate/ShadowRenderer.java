package net.caffeinemc.mods.sodium.client.render.immediate;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureBatch;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureMatrices;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureState;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.util.Arrays;

public class ShadowRenderer {
    private static final int QUAD_FLOATS = 10;
    private static final CaptureState KEY = new CaptureState();

    private static float[] quads = new float[QUAD_FLOATS * 16];
    private static int quadCount;

    public static void begin() {
        quadCount = 0;
    }

    public static void quad(double x0, double x1, double y, double z0, double z1, float u0, float u1, float v0, float v1, float alpha) {
        int offset = quadCount * QUAD_FLOATS;

        if (offset + QUAD_FLOATS > quads.length) {
            quads = Arrays.copyOf(quads, quads.length * 2);
        }

        quads[offset] = (float) x0;
        quads[offset + 1] = (float) x1;
        quads[offset + 2] = (float) y;
        quads[offset + 3] = (float) z0;
        quads[offset + 4] = (float) z1;
        quads[offset + 5] = u0;
        quads[offset + 6] = u1;
        quads[offset + 7] = v0;
        quads[offset + 8] = v1;
        quads[offset + 9] = alpha;
        quadCount++;
    }

    public static boolean submit() {
        if (quadCount == 0) {
            return true;
        }

        CaptureState draw = Capturer.evaluateDraw();

        if (draw == null) {
            return false;
        }

        KEY.copyKeyFrom(draw);

        float alphaRef = draw.alphaRef;
        boolean lightmapped = draw.lightmapped;
        int light = lightmapped ? Capturer.currentLight() : 0;
        int vertices = quadCount * 4;

        CaptureBatch batch = Capturer.deferredBatch(KEY, vertices);
        int slot = batch.slot(KEY);
        int flags = (draw.textured ? 0xFF : 0) | (lightmapped ? 0xFF00 : 0) | ((slot * 32) << 24);
        long pointer = batch.reserve(vertices);

        Matrix4f modelView = CaptureMatrices.MODELVIEW.top();
        float m00 = modelView.m00(), m01 = modelView.m01(), m02 = modelView.m02();
        float m10 = modelView.m10(), m11 = modelView.m11(), m12 = modelView.m12();
        float m20 = modelView.m20(), m21 = modelView.m21(), m22 = modelView.m22();
        float m30 = modelView.m30(), m31 = modelView.m31(), m32 = modelView.m32();

        float[] data = quads;

        for (int quad = 0; quad < quadCount; quad++) {
            int offset = quad * QUAD_FLOATS;
            float x0 = data[offset];
            float x1 = data[offset + 1];
            float y = data[offset + 2];
            float z0 = data[offset + 3];
            float z1 = data[offset + 4];
            float u0 = data[offset + 5];
            float u1 = data[offset + 6];
            float v0 = data[offset + 7];
            float v1 = data[offset + 8];
            int color = ((int) (data[offset + 9] * 255.0F) << 24) | 0x00FFFFFF;

            float bx = m10 * y + m30;
            float by = m11 * y + m31;
            float bz = m12 * y + m32;

            pointer = vertex(pointer, m00 * x0 + m20 * z0 + bx, m01 * x0 + m21 * z0 + by, m02 * x0 + m22 * z0 + bz, u0, v0, color, light, alphaRef, flags);
            pointer = vertex(pointer, m00 * x0 + m20 * z1 + bx, m01 * x0 + m21 * z1 + by, m02 * x0 + m22 * z1 + bz, u0, v1, color, light, alphaRef, flags);
            pointer = vertex(pointer, m00 * x1 + m20 * z1 + bx, m01 * x1 + m21 * z1 + by, m02 * x1 + m22 * z1 + bz, u1, v1, color, light, alphaRef, flags);
            pointer = vertex(pointer, m00 * x1 + m20 * z0 + bx, m01 * x1 + m21 * z0 + by, m02 * x1 + m22 * z0 + bz, u1, v0, color, light, alphaRef, flags);
        }

        quadCount = 0;

        return true;
    }

    public static int count() {
        return quadCount;
    }

    public static float get(int quad, int index) {
        return quads[quad * QUAD_FLOATS + index];
    }

    private static long vertex(long pointer, float x, float y, float z, float u, float v, int color, int light, float alphaRef, int flags) {
        MemoryUtil.memPutFloat(pointer, x);
        MemoryUtil.memPutFloat(pointer + 4, y);
        MemoryUtil.memPutFloat(pointer + 8, z);
        MemoryUtil.memPutFloat(pointer + 12, u);
        MemoryUtil.memPutFloat(pointer + 16, v);
        MemoryUtil.memPutInt(pointer + 20, color);
        MemoryUtil.memPutInt(pointer + 24, 0);
        MemoryUtil.memPutInt(pointer + 28, light);
        MemoryUtil.memPutFloat(pointer + 32, alphaRef);
        MemoryUtil.memPutInt(pointer + 36, flags);

        return pointer + CaptureBatch.STRIDE;
    }
}
