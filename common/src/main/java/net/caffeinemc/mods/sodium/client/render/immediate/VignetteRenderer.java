package net.caffeinemc.mods.sodium.client.render.immediate;

import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.Tesselator;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public class VignetteRenderer {
    private static final int GRID = 16;
    private static final float THRESHOLD = 0.5F / 255.0F;

    private static int texture = -1;
    private static boolean[] cells;

    public static void invalidate() {
        texture = -1;
        cells = null;
    }

    public static boolean render(Tesselator tesselator, double width, double height) {
        BufferBuilder buffer = tesselator.getBuffer();
        GlStateManager.Color color = GlStateManager.COLOR;

        if (Math.max(color.r, Math.max(color.g, color.b)) < THRESHOLD) {
            buffer.end();
            buffer.clear();
            return true;
        }

        boolean[] mask = mask(GlStateManager.TEXTURES[GlStateManager.texture].texture);

        if (mask == null) {
            return false;
        }

        buffer.end();
        buffer.clear();
        buffer.begin(GL11.GL_QUADS, buffer.getFormat());

        float step = 1.0F / GRID;

        for (int row = 0; row < GRID; row++) {
            float v0 = row * step;
            float v1 = (row + 1) * step;
            int column = 0;

            while (column < GRID) {
                if (!mask[row * GRID + column]) {
                    column++;
                    continue;
                }

                int start = column;

                while (column < GRID && mask[row * GRID + column]) {
                    column++;
                }

                float u0 = start * step;
                float u1 = column * step;

                buffer.vertex(u0 * width, v1 * height, -90.0).texture(u0, v1).nextVertex();
                buffer.vertex(u1 * width, v1 * height, -90.0).texture(u1, v1).nextVertex();
                buffer.vertex(u1 * width, v0 * height, -90.0).texture(u1, v0).nextVertex();
                buffer.vertex(u0 * width, v0 * height, -90.0).texture(u0, v0).nextVertex();
            }
        }

        if (buffer.getVertexCount() == 0) {
            buffer.end();
            buffer.clear();
            return true;
        }

        tesselator.end();

        return true;
    }

    private static boolean[] mask(int id) {
        if (id == texture) {
            return cells;
        }

        texture = id;
        cells = null;

        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);

        if (width < GRID || height < GRID || width % GRID != 0 || height % GRID != 0) {
            return null;
        }

        ByteBuffer pixels = MemoryUtil.memAlloc(width * height * 4);

        try {
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);

            boolean[] result = new boolean[GRID * GRID];
            int cellWidth = width / GRID;
            int cellHeight = height / GRID;

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int offset = (y * width + x) * 4;

                    if ((pixels.get(offset) | pixels.get(offset + 1) | pixels.get(offset + 2)) == 0) {
                        continue;
                    }

                    int minColumn = Math.max(0, (x - 1) / cellWidth);
                    int maxColumn = Math.min(GRID - 1, (x + 1) / cellWidth);
                    int minRow = Math.max(0, (y - 1) / cellHeight);
                    int maxRow = Math.min(GRID - 1, (y + 1) / cellHeight);

                    for (int row = minRow; row <= maxRow; row++) {
                        for (int column = minColumn; column <= maxColumn; column++) {
                            result[row * GRID + column] = true;
                        }
                    }
                }
            }

            cells = result;
        } finally {
            MemoryUtil.memFree(pixels);
        }

        return cells;
    }
}
