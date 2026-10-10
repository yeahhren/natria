package net.caffeinemc.mods.sodium.client.render.immediate;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

// Renders `GL_QUADS` meshes as triangles
public class QuadRenderer {
    private static int buffer;
    private static int quadCapacity;

    public static void drawQuads(int firstVertex, int vertexCount) {
        int quads = vertexCount / 4;

        if (quads <= 0) {
            return;
        }

        if (GL11.glGetInteger(GL11.GL_LIST_INDEX) != 0) {
            GL11.glDrawArrays(GL11.GL_QUADS, firstVertex, vertexCount);
            return;
        }

        int firstQuad = firstVertex / 4;
        bind(firstQuad + quads);

        GL11.glDrawElements(GL11.GL_TRIANGLES, quads * 6, GL11.GL_UNSIGNED_INT, (long) firstQuad * 6L * Integer.BYTES);
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
    }

    public static void bindFor(int quads) {
        bind(quads);
    }

    private static void bind(int quads) {
        if (buffer == 0) {
            buffer = GL15.glGenBuffers();
        }

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, buffer);

        if (quads <= quadCapacity) {
            return;
        }

        int capacity = Math.max(quads, Math.max(quadCapacity * 2, 4096));
        long size = (long) capacity * 6L * Integer.BYTES;
        long data = MemoryUtil.nmemAlloc(size);

        try {
            for (int quad = 0; quad < capacity; quad++) {
                long pointer = data + (long) quad * 6L * Integer.BYTES;
                int base = quad * 4;

                MemoryUtil.memPutInt(pointer, base);
                MemoryUtil.memPutInt(pointer + 4, base + 1);
                MemoryUtil.memPutInt(pointer + 8, base + 2);
                MemoryUtil.memPutInt(pointer + 12, base + 2);
                MemoryUtil.memPutInt(pointer + 16, base + 3);
                MemoryUtil.memPutInt(pointer + 20, base);
            }

            GL15.nglBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, size, data, GL15.GL_STATIC_DRAW);
        } finally {
            MemoryUtil.nmemFree(data);
        }

        quadCapacity = capacity;
    }
}
