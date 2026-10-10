package net.caffeinemc.mods.sodium.client.render.immediate;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.VertexFormat;
import net.minecraft.client.render.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL11;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.List;

public class BufferRenderer {
    public static void draw(BufferBuilder builder) {
        int vertexCount = builder.getVertexCount();

        if (vertexCount <= 0) {
            return;
        }

        if (Capturer.isRegionActive() && Capturer.trySubmit(builder)) {
            return;
        }

        VertexFormat format = builder.getFormat();
        int stride = format.getVertexSize();
        ByteBuffer buffer = builder.getBuffer();
        List<VertexFormatElement> elements = format.getElements();

        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            int type = element.getType().getGlCode();
            ((Buffer) buffer).position(format.getOffset(i));

            switch (element.getUsage()) {
                case POSITION -> {
                    GL11.glVertexPointer(element.getCount(), type, stride, buffer);
                    GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
                }
                case UV -> {
                    GLX.clientActiveTexture(GLX.GL_TEXTURE0 + element.getIndex());
                    GL11.glTexCoordPointer(element.getCount(), type, stride, buffer);
                    GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                    GLX.clientActiveTexture(GLX.GL_TEXTURE0);
                }
                case COLOR -> {
                    GL11.glColorPointer(element.getCount(), type, stride, buffer);
                    GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
                }
                case NORMAL -> {
                    GL11.glNormalPointer(type, stride, buffer);
                    GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY);
                }
                default -> {
                }
            }
        }

        if (builder.getDrawMode() == GL11.GL_QUADS) {
            QuadRenderer.drawQuads(0, vertexCount);
        } else {
            GL11.glDrawArrays(builder.getDrawMode(), 0, vertexCount);
        }

        //noinspection ForLoopReplaceableByForEach
        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);

            switch (element.getUsage()) {
                case POSITION -> GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
                case UV -> {
                    GLX.clientActiveTexture(GLX.GL_TEXTURE0 + element.getIndex());
                    GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
                    GLX.clientActiveTexture(GLX.GL_TEXTURE0);
                }
                case COLOR -> {
                    GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
                    GlStateManager.clearColor();
                }
                case NORMAL -> GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY);
                default -> {
                }
            }
        }
    }
}
