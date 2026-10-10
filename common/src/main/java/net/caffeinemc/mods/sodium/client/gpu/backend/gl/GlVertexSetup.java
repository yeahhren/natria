package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormatElement;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL43C;

public class GlVertexSetup {
    public static void setupFormat(GlCaps caps, int vertexArray, @Nullable VertexFormat format, int[] locations) {
        if (format == null) {
            return;
        }

        GL30C.glBindVertexArray(vertexArray);

        for (VertexFormatElement element : format.getElements()) {
            int location = locations[element.index()];
            GL20C.glEnableVertexAttribArray(location);

            if (caps.features.vertexAttribBinding()) {
                if (element.format().integer()) {
                    GL43C.glVertexAttribIFormat(location, element.format().components(), element.format().glType(), element.offset());
                } else {
                    GL43C.glVertexAttribFormat(location, element.format().components(), element.format().glType(), element.format().normalized(), element.offset());
                }

                GL43C.glVertexAttribBinding(location, 0);
            }
        }

        GL30C.glBindVertexArray(0);
    }

    public static void bindPointers(GlCaps caps, VertexFormat format, int[] locations, long baseOffset) {
        int stride = format.getVertexSize();

        for (VertexFormatElement element : format.getElements()) {
            int location = locations[element.index()];
            long pointer = baseOffset + element.offset();

            if (element.format().integer() && caps.features.integerAttributes()) {
                GL30C.glVertexAttribIPointer(location, element.format().components(), element.format().glType(), stride, pointer);
            } else {
                GL20C.glVertexAttribPointer(location, element.format().components(), element.format().glType(), element.format().normalized(), stride, pointer);
            }
        }
    }

    public static void enableArrays(VertexFormat format, int[] locations) {
        for (VertexFormatElement element : format.getElements()) {
            GL20C.glEnableVertexAttribArray(locations[element.index()]);
        }
    }

    public static void disableArrays(VertexFormat format, int[] locations) {
        for (VertexFormatElement element : format.getElements()) {
            GL20C.glDisableVertexAttribArray(locations[element.index()]);
        }
    }
}
