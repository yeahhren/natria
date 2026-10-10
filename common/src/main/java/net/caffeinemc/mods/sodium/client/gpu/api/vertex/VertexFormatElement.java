package net.caffeinemc.mods.sodium.client.gpu.api.vertex;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;

public record VertexFormatElement(String name, int index, GpuFormat format, int offset) {
    public int byteSize() {
        return this.format.pixelSize();
    }
}
