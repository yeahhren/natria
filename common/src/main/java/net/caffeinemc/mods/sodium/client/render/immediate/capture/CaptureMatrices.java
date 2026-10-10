package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.nio.FloatBuffer;

public class CaptureMatrices {
    public static final int TEXTURE_UNITS = 3;

    public static final MatrixStack MODELVIEW = new MatrixStack(64);
    public static final MatrixStack PROJECTION = new MatrixStack(8);
    public static final MatrixStack[] TEXTURE = new MatrixStack[TEXTURE_UNITS];

    private static final FloatBuffer SCRATCH = BufferUtils.createFloatBuffer(16);

    private static int mode = GL11.GL_MODELVIEW;
    private static int glMode = GL11.GL_MODELVIEW;
    private static boolean glModeDirty;

    static {
        for (int i = 0; i < TEXTURE_UNITS; i++) {
            TEXTURE[i] = new MatrixStack(8);
        }
    }

    public static int mode() {
        return mode;
    }

    public static void setMode(int value) {
        mode = value;
        glModeDirty = mode != glMode;
    }

    public static boolean isCurrentTracked() {
        return mode != GL11.GL_TEXTURE || GlStateManager.texture < TEXTURE_UNITS;
    }

    public static MatrixStack current() {
        return switch (mode) {
            case GL11.GL_PROJECTION -> PROJECTION;
            case GL11.GL_TEXTURE -> TEXTURE[Math.min(GlStateManager.texture, TEXTURE_UNITS - 1)];
            default -> MODELVIEW;
        };
    }

    public static void syncFromGl() {
        glMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        mode = glMode;
        glModeDirty = false;

        read(GL11.GL_MODELVIEW_MATRIX, MODELVIEW);
        read(GL11.GL_PROJECTION_MATRIX, PROJECTION);

        int active = GlStateManager.texture;

        for (int i = 0; i < TEXTURE_UNITS; i++) {
            GL13.glActiveTexture(GLX.GL_TEXTURE0 + i);
            read(GL11.GL_TEXTURE_MATRIX, TEXTURE[i]);
        }

        GL13.glActiveTexture(GLX.GL_TEXTURE0 + active);
    }

    private static void read(int name, MatrixStack stack) {
        SCRATCH.clear();
        GL11.glGetFloatv(name, SCRATCH);
        stack.reset(SCRATCH);
    }

    public static void applyTopsToGl() {
        boolean texturesDirty = false;

        for (int i = 0; i < TEXTURE_UNITS; i++) {
            texturesDirty |= TEXTURE[i].isGlDirty();
        }

        if (!MODELVIEW.isGlDirty() && !PROJECTION.isGlDirty() && !texturesDirty && !glModeDirty) {
            return;
        }

        load(GL11.GL_MODELVIEW, MODELVIEW);
        load(GL11.GL_PROJECTION, PROJECTION);

        if (texturesDirty) {
            int active = GlStateManager.texture;

            for (int i = 0; i < TEXTURE_UNITS; i++) {
                if (TEXTURE[i].isGlDirty()) {
                    GL13.glActiveTexture(GLX.GL_TEXTURE0 + i);
                    load(GL11.GL_TEXTURE, TEXTURE[i]);
                }
            }

            GL13.glActiveTexture(GLX.GL_TEXTURE0 + active);
        }

        GL11.glMatrixMode(mode);
        glMode = mode;
        glModeDirty = false;
    }

    private static void load(int target, MatrixStack stack) {
        if (!stack.isGlDirty()) {
            return;
        }

        GL11.glMatrixMode(target);
        SCRATCH.clear();
        stack.top().get(SCRATCH);
        GL11.glLoadMatrixf(SCRATCH);
        stack.markGlClean();
    }

    public static void finishToGl() {
        finish(GL11.GL_MODELVIEW, MODELVIEW);
        finish(GL11.GL_PROJECTION, PROJECTION);

        int active = GlStateManager.texture;

        for (int i = 0; i < TEXTURE_UNITS; i++) {
            if (TEXTURE[i].depth() > 0 || TEXTURE[i].isGlDirty()) {
                GL13.glActiveTexture(GLX.GL_TEXTURE0 + i);
                finish(GL11.GL_TEXTURE, TEXTURE[i]);
            }
        }

        GL13.glActiveTexture(GLX.GL_TEXTURE0 + active);
        GL11.glMatrixMode(mode);
        glMode = mode;
        glModeDirty = false;
    }

    private static void finish(int target, MatrixStack stack) {
        if (stack.depth() == 0 && !stack.isGlDirty()) {
            return;
        }

        GL11.glMatrixMode(target);

        for (int i = 0; i < stack.depth(); i++) {
            SCRATCH.clear();
            stack.level(i).get(SCRATCH);
            GL11.glLoadMatrixf(SCRATCH);
            GL11.glPushMatrix();
        }

        SCRATCH.clear();
        stack.top().get(SCRATCH);
        GL11.glLoadMatrixf(SCRATCH);
        stack.markGlClean();
    }

    public static void readCurrent(int name, FloatBuffer out) {
        MatrixStack stack = switch (name) {
            case GL11.GL_PROJECTION_MATRIX -> PROJECTION;
            case GL11.GL_TEXTURE_MATRIX -> TEXTURE[Math.min(GlStateManager.texture, TEXTURE_UNITS - 1)];
            default -> MODELVIEW;
        };

        int position = out.position();
        stack.top().get(position, out);
    }
}
