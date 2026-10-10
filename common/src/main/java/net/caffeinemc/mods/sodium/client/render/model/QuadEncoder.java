package net.caffeinemc.mods.sodium.client.render.model;

import net.minecraft.client.render.vertex.BufferBuilder;
import net.caffeinemc.mods.sodium.client.render.vertex.VertexConsumerUtils;
import net.caffeinemc.mods.sodium.api.math.MatrixHelper;
import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.api.util.NormI8;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.caffeinemc.mods.sodium.api.vertex.format.common.EntityVertex;
import org.joml.Math;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

public class QuadEncoder {
    public static void writeQuadVertices(MutableQuadViewImpl quad, BufferBuilder bufferBuilder, int overlay, Matrix4f matPosition, boolean trustedNormals, Matrix3f matNormal) {
        writeQuadVertices(quad, VertexBufferWriter.of(bufferBuilder), overlay, matPosition, trustedNormals, matNormal);
    }

    public static void writeQuadVertices(MutableQuadViewImpl quad, VertexBufferWriter writer, int overlay, Matrix4f matPosition, boolean trustedNormals, Matrix3f matNormal) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long buffer = stack.nmalloc(4 * EntityVertex.STRIDE);
            long ptr = buffer;

            final boolean useNormals = quad.hasVertexNormals();

            // The packed transformed normal vector
            int normal = 0;

            if (useNormals) {
                quad.populateMissingNormals();
            } else {
                normal = MatrixHelper.transformNormal(matNormal, trustedNormals, quad.packedFaceNormal());
            }

            for (int i = 0; i < 4; i++) {
                // The position vector
                float x = quad.getX(i);
                float y = quad.getY(i);
                float z = quad.getZ(i);

                // The transformed position vector
                float xt = MatrixHelper.transformPositionX(matPosition, x, y, z);
                float yt = MatrixHelper.transformPositionY(matPosition, x, y, z);
                float zt = MatrixHelper.transformPositionZ(matPosition, x, y, z);

                if (useNormals) {
                    normal = MatrixHelper.transformNormal(matNormal, trustedNormals, quad.packedNormal(i));
                }

                EntityVertex.write(ptr, xt, yt, zt, ColorARGB.toABGR(quad.baseColor(i)), quad.getTexU(i), quad.getTexV(i), overlay, quad.getLight(i), normal);
                ptr += EntityVertex.STRIDE;
            }

            writer.push(stack, buffer, 4, EntityVertex.FORMAT);
        }
    }
}
