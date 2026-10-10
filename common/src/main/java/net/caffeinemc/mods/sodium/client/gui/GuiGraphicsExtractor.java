package net.caffeinemc.mods.sodium.client.gui;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.caffeinemc.mods.sodium.client.gui.cursor.CursorType;
import net.caffeinemc.mods.sodium.client.gui.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.resource.Identifier;
import net.minecraft.text.Text;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;

public class GuiGraphicsExtractor {
    private final Minecraft client;
    private final int guiWidth;
    private final int guiHeight;
    private final int scale;
    private final IntArrayList scissorStack = new IntArrayList();

    private boolean fillBatchOpen;
    private CursorType requestedCursor = CursorTypes.ARROW;

    public GuiGraphicsExtractor(Minecraft client) {
        this.client = client;

        Window window = new Window(client);
        this.guiWidth = window.getWidth();
        this.guiHeight = window.getHeight();
        this.scale = window.getScale();
    }

    public int guiWidth() {
        return this.guiWidth;
    }

    public int guiHeight() {
        return this.guiHeight;
    }

    public int guiScale() {
        return this.scale;
    }

    public void fill(int x1, int y1, int x2, int y2, int color) {
        if (x1 < x2) {
            int i = x1;
            x1 = x2;
            x2 = i;
        }

        if (y1 < y2) {
            int i = y1;
            y1 = y2;
            y2 = i;
        }

        int a = (color >>> 24) & 0xFF;
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;

        BufferBuilder buffer = this.beginFillBatch();
        buffer.vertex(x1, y2, 0.0).color(r, g, b, a).nextVertex();
        buffer.vertex(x2, y2, 0.0).color(r, g, b, a).nextVertex();
        buffer.vertex(x2, y1, 0.0).color(r, g, b, a).nextVertex();
        buffer.vertex(x1, y1, 0.0).color(r, g, b, a).nextVertex();
    }

    public void fillGradient(int x1, int y1, int x2, int y2, int colorTop, int colorBottom) {
        BufferBuilder buffer = this.beginFillBatch();
        int a1 = (colorTop >>> 24) & 0xFF, r1 = (colorTop >>> 16) & 0xFF, g1 = (colorTop >>> 8) & 0xFF, b1 = colorTop & 0xFF;
        int a2 = (colorBottom >>> 24) & 0xFF, r2 = (colorBottom >>> 16) & 0xFF, g2 = (colorBottom >>> 8) & 0xFF, b2 = colorBottom & 0xFF;

        buffer.vertex(x2, y1, 0.0).color(r1, g1, b1, a1).nextVertex();
        buffer.vertex(x1, y1, 0.0).color(r1, g1, b1, a1).nextVertex();
        buffer.vertex(x1, y2, 0.0).color(r2, g2, b2, a2).nextVertex();
        buffer.vertex(x2, y2, 0.0).color(r2, g2, b2, a2).nextVertex();
    }

    public void outline(int x, int y, int width, int height, int color) {
        this.fill(x, y, x + width, y + 1, color);
        this.fill(x, y + height - 1, x + width, y + height, color);
        this.fill(x, y + 1, x + 1, y + height - 1, color);
        this.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    private BufferBuilder beginFillBatch() {
        BufferBuilder buffer = Tesselator.getInstance().getBuffer();

        if (!this.fillBatchOpen) {
            buffer.begin(GL11C.GL_QUADS, DefaultVertexFormat.POSITION_COLOR);
            this.fillBatchOpen = true;
        }

        return buffer;
    }

    public void flush() {
        if (!this.fillBatchOpen) {
            return;
        }

        this.fillBatchOpen = false;

        GlStateManager.disableTexture();
        GlStateManager.enableBlend();
        GlStateManager.disableAlphaTest();
        GlStateManager.blendFuncSeparate(GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ONE, GL11C.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);

        Tesselator.getInstance().end();

        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    public int text(TextRenderer font, String text, int x, int y, int color) {
        return this.text(font, text, x, y, color, true);
    }

    public int text(TextRenderer font, String text, int x, int y, int color, boolean shadow) {
        this.flush();

        if ((color & 0xFC000000) == 0) {
            return x;
        }

        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ONE, GL11C.GL_ZERO);

        return font.draw(text, (float) x, (float) y, color, shadow);
    }

    public int text(TextRenderer font, Text text, int x, int y, int color) {
        return this.text(font, text.getFormattedString(), x, y, color, true);
    }

    public int text(TextRenderer font, Text text, int x, int y, int color, boolean shadow) {
        return this.text(font, text.getFormattedString(), x, y, color, shadow);
    }

    public void centeredText(TextRenderer font, String text, int centerX, int y, int color) {
        this.text(font, text, centerX - font.getWidth(text) / 2, y, color, true);
    }

    public void centeredText(TextRenderer font, Text text, int centerX, int y, int color) {
        this.centeredText(font, text.getFormattedString(), centerX, y, color);
    }

    public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        this.blit(texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, 0xFFFFFFFF);
    }

    public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight, int color) {
        this.blit(texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, color);
    }

    public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        this.blit(texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight, 0xFFFFFFFF);
    }

    public void blit(Identifier texture, int x, int y, float u, float v, int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight, int color) {
        this.flush();

        this.client.getTextureManager().bind(texture);

        float u1 = u / textureWidth;
        float u2 = (u + regionWidth) / textureWidth;
        float v1 = v / textureHeight;
        float v2 = (v + regionHeight) / textureHeight;

        int a = (color >>> 24) & 0xFF;
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;

        GlStateManager.enableTexture();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11C.GL_SRC_ALPHA, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ONE, GL11C.GL_ZERO);
        GlStateManager.color4f(1.0f, 1.0f, 1.0f, 1.0f);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.getBuffer();
        buffer.begin(GL11C.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.vertex(x, y + height, 0.0).texture(u1, v2).color(r, g, b, a).nextVertex();
        buffer.vertex(x + width, y + height, 0.0).texture(u2, v2).color(r, g, b, a).nextVertex();
        buffer.vertex(x + width, y, 0.0).texture(u2, v1).color(r, g, b, a).nextVertex();
        buffer.vertex(x, y, 0.0).texture(u1, v1).color(r, g, b, a).nextVertex();
        tesselator.end();
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        this.flush();

        if (!this.scissorStack.isEmpty()) {
            int size = this.scissorStack.size();
            x1 = Math.max(x1, this.scissorStack.getInt(size - 4));
            y1 = Math.max(y1, this.scissorStack.getInt(size - 3));
            x2 = Math.min(x2, this.scissorStack.getInt(size - 2));
            y2 = Math.min(y2, this.scissorStack.getInt(size - 1));
        }

        this.scissorStack.add(x1);
        this.scissorStack.add(y1);
        this.scissorStack.add(x2);
        this.scissorStack.add(y2);

        this.applyScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        this.flush();

        int size = this.scissorStack.size();

        if (size < 4) {
            throw new IllegalStateException("Scissor stack underflow");
        }

        this.scissorStack.removeElements(size - 4, size);

        Capturer.barrier();

        if (this.scissorStack.isEmpty()) {
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
        } else {
            int top = this.scissorStack.size();
            this.applyScissor(this.scissorStack.getInt(top - 4), this.scissorStack.getInt(top - 3),
                    this.scissorStack.getInt(top - 2), this.scissorStack.getInt(top - 1));
        }
    }

    private void applyScissor(int x1, int y1, int x2, int y2) {
        int width = Math.max(0, x2 - x1);
        int height = Math.max(0, y2 - y1);

        Capturer.barrier();
        GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
        GL11C.glScissor(x1 * this.scale, (this.guiHeight - y1 - height) * this.scale, width * this.scale, height * this.scale);
    }

    public void pushTranslation(float x, float y) {
        this.flush();
        GlStateManager.pushMatrix();
        GlStateManager.translatef(x, y, 0.0F);
    }

    public void popTranslation() {
        this.flush();
        GlStateManager.popMatrix();
    }

    public void nextStratum() {
        this.flush();
    }

    public void requestCursor(CursorType cursor) {
        this.requestedCursor = cursor;
    }

    public CursorType getRequestedCursor() {
        return this.requestedCursor;
    }

    public void end() {
        this.flush();

        if (!this.scissorStack.isEmpty()) {
            Capturer.barrier();
            this.scissorStack.clear();
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
        }
    }
}
