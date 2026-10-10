package net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl;

import net.caffeinemc.mods.sodium.api.memory.MemoryIntrinsics;
import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.caffeinemc.mods.sodium.client.util.Mth;

public class LegacyChunkVertex implements ChunkVertexType {
    public static final int STRIDE = 20;

    public static final VertexFormat VERTEX_FORMAT = VertexFormat.builder(0)
            .addAttribute("a_Position", GpuFormat.RGB16_USCALED)
            .addAttribute("a_DrawParams", GpuFormat.RG8_USCALED)
            .addAttribute("a_Color", GpuFormat.RGBA8_UNORM)
            .addAttribute("a_TexCoord", GpuFormat.RG16_USCALED)
            .addAttribute("a_LightCoord", GpuFormat.RG8_USCALED)
            .padding(2)
            .build();

    public static final int POSITION_MAX_VALUE = 1 << 16;
    public static final int TEXTURE_MAX_VALUE = 1 << 15;

    private static final float MODEL_ORIGIN = 8.0f;
    private static final float MODEL_RANGE = 32.0f;

    @Override
    public VertexFormat getVertexFormat() {
        return VERTEX_FORMAT;
    }

    @Override
    public ChunkVertexEncoder getEncoder() {
        return (ptr, materialBits, vertices, section) -> {
            float texCentroidU = 0.0f;
            float texCentroidV = 0.0f;

            for (var vertex : vertices) {
                texCentroidU += vertex.u;
                texCentroidV += vertex.v;
            }

            texCentroidU *= (1.0f / 4.0f);
            texCentroidV *= (1.0f / 4.0f);

            for (int i = 0; i < 4; i++) {
                var vertex = vertices[i];

                MemoryIntrinsics.putShort(ptr, (short) quantizePosition(vertex.x));
                MemoryIntrinsics.putShort(ptr + 2L, (short) quantizePosition(vertex.y));
                MemoryIntrinsics.putShort(ptr + 4L, (short) quantizePosition(vertex.z));
                MemoryIntrinsics.putByte(ptr + 6L, (byte) section);
                MemoryIntrinsics.putByte(ptr + 7L, (byte) materialBits);
                MemoryIntrinsics.putInt(ptr + 8L, ColorARGB.mulRGB(vertex.color, vertex.ao));
                MemoryIntrinsics.putShort(ptr + 12L, (short) encodeTexture(texCentroidU, vertex.u));
                MemoryIntrinsics.putShort(ptr + 14L, (short) encodeTexture(texCentroidV, vertex.v));
                MemoryIntrinsics.putShort(ptr + 16L, (short) encodeLight(vertex.light));
                MemoryIntrinsics.putShort(ptr + 18L, (short) 0);

                ptr += STRIDE;
            }

            return ptr;
        };
    }

    private static int quantizePosition(float position) {
        int value = (int) (((MODEL_ORIGIN + position) / MODEL_RANGE) * POSITION_MAX_VALUE);
        return Mth.clamp(value, 0, POSITION_MAX_VALUE - 1);
    }

    private static int encodeTexture(float center, float x) {
        int bias = (x < center) ? 1 : -1;
        int quantized = Math.round(x * TEXTURE_MAX_VALUE) + bias;

        return (quantized & 0x7FFF) | ((bias >>> 31) << 15);
    }

    private static int encodeLight(int light) {
        int sky = Mth.clamp(((light >>> 16) & 0xFF) + 8, 8, 248);
        int block = Mth.clamp((light & 0xFF) + 8, 8, 248);

        return (block << 0) | (sky << 8);
    }
}
