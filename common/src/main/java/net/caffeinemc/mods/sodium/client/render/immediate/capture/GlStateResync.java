package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public class GlStateResync {
    public static void resyncEnablesAndLighting() {
        resync(GlStateManager.ALPHA_TEST.state, GL11.GL_ALPHA_TEST);
        resync(GlStateManager.LIGHTING, GL11.GL_LIGHTING);

        for (int i = 0; i < GlStateManager.LIGHT_STATES.length; i++) {
            resync(GlStateManager.LIGHT_STATES[i], GL11.GL_LIGHT0 + i);
        }

        resync(GlStateManager.COLOR_MATERIAL.state, GL11.GL_COLOR_MATERIAL);
        resync(GlStateManager.BLEND.state, GL11.GL_BLEND);
        resync(GlStateManager.DEPTH.state, GL11.GL_DEPTH_TEST);
        resync(GlStateManager.FOG.state, GL11.GL_FOG);
        resync(GlStateManager.CULL.state, GL11.GL_CULL_FACE);
        resync(GlStateManager.POLYGON_OFFSET.fill, GL11.GL_POLYGON_OFFSET_FILL);
        resync(GlStateManager.POLYGON_OFFSET.line, GL11.GL_POLYGON_OFFSET_LINE);
        resync(GlStateManager.COLOR_LOGIC.state, GL11.GL_COLOR_LOGIC_OP);
        resync(GlStateManager.NORMALIZE, GL11.GL_NORMALIZE);
        resync(GlStateManager.RESCALE_NORMAL, 32826);
        resync(GlStateManager.TEX_GEN.s.state, GL11.GL_TEXTURE_GEN_S);
        resync(GlStateManager.TEX_GEN.t.state, GL11.GL_TEXTURE_GEN_T);
        resync(GlStateManager.TEX_GEN.r.state, GL11.GL_TEXTURE_GEN_R);
        resync(GlStateManager.TEX_GEN.q.state, GL11.GL_TEXTURE_GEN_Q);

        int active = GlStateManager.texture;

        for (int i = 0; i < CaptureMatrices.TEXTURE_UNITS; i++) {
            GL13.glActiveTexture(GLX.GL_TEXTURE0 + i);
            resync(GlStateManager.TEXTURES[i].state, GL11.GL_TEXTURE_2D);
        }

        GL13.glActiveTexture(GLX.GL_TEXTURE0 + active);

        GlStateManager.shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
        GlStateManager.COLOR_MATERIAL.face = GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_FACE);
        GlStateManager.COLOR_MATERIAL.mode = GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_PARAMETER);
    }

    private static void resync(GlStateManager.GlState state, int cap) {
        state.enabled = GL11.glIsEnabled(cap);
    }
}
