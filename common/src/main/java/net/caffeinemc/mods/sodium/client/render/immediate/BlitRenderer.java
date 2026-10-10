package net.caffeinemc.mods.sodium.client.render.immediate;

import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.BufferUploader;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import org.lwjgl.opengl.GL11;

public class BlitRenderer {
    private static final float TEXEL = 0.00390625F;

    private static final BufferBuilder BUFFER = new BufferBuilder(4096);
    private static final BufferUploader UPLOADER = new BufferUploader();

    private static int depth;
    private static boolean building;

    public static void begin() {
        depth++;
    }

    public static boolean isActive() {
        return depth > 0;
    }

    public static void blit(int x, int y, int u, int v, int width, int height, float z) {
        if (!building) {
            BUFFER.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX);
            building = true;
        }

        BUFFER.vertex(x, y + height, z).texture(u * TEXEL, (v + height) * TEXEL).nextVertex();
        BUFFER.vertex(x + width, y + height, z).texture((u + width) * TEXEL, (v + height) * TEXEL).nextVertex();
        BUFFER.vertex(x + width, y, z).texture((u + width) * TEXEL, v * TEXEL).nextVertex();
        BUFFER.vertex(x, y, z).texture(u * TEXEL, v * TEXEL).nextVertex();
    }

    public static void flush() {
        if (!building) {
            return;
        }

        building = false;
        BUFFER.end();
        UPLOADER.end(BUFFER);
    }

    public static void end() {
        flush();

        if (depth > 0) {
            depth--;
        }
    }
}
