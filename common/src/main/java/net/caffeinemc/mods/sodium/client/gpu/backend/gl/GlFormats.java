package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL30C;

public class GlFormats {
    public static int texelFormat(@Nullable GpuFormat format) {
        if (format == null) {
            return GL30C.GL_R32I;
        }

        return switch (format) {
            case R32_SINT -> GL30C.GL_R32I;
            case R32_UINT -> GL30C.GL_R32UI;
            case RG32_UINT -> GL30C.GL_RG32UI;
            case R32_FLOAT -> GL30C.GL_R32F;
            case RGBA32_FLOAT -> GL30C.GL_RGBA32F;
            case RGBA8_UNORM -> GL30C.GL_RGBA8;
            default -> throw new IllegalArgumentException("Unsupported texel buffer format " + format);
        };
    }
}
