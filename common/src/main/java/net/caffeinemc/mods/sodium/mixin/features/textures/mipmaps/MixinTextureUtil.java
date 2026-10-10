package net.caffeinemc.mods.sodium.mixin.features.textures.mipmaps;

import net.minecraft.client.render.texture.TextureUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureUtil.class)
public class MixinTextureUtil {
    @Unique
    private static final float[] TO_LINEAR = new float[256];

    static {
        for (int i = 0; i < 256; i++) {
            TO_LINEAR[i] = (float) Math.pow(i / 255.0F, 2.2);
        }
    }

    @Inject(method = "blendPixels", at = @At("HEAD"), cancellable = true)
    private static void blendTransparentPixels(int topLeft, int topRight, int bottomLeft, int bottomRight, boolean transparent, CallbackInfoReturnable<Integer> cir) {
        if (!transparent) {
            return;
        }

        float alpha = 0.0F;
        float weight = 0.0F;
        float red = 0.0F;
        float green = 0.0F;
        float blue = 0.0F;

        for (int i = 0; i < 4; i++) {
            int color = switch (i) {
                case 0 -> topLeft;
                case 1 -> topRight;
                case 2 -> bottomLeft;
                default -> bottomRight;
            };

            int a = color >>> 24;

            if (a == 0) {
                continue;
            }

            float linearAlpha = TO_LINEAR[a];
            float coverage = a / 255.0F;

            alpha += linearAlpha;
            weight += coverage;
            red += TO_LINEAR[(color >> 16) & 0xFF] * coverage;
            green += TO_LINEAR[(color >> 8) & 0xFF] * coverage;
            blue += TO_LINEAR[color & 0xFF] * coverage;
        }

        int outAlpha = (int) (Math.pow(alpha / 4.0F, 0.45454545454545453) * 255.0);

        if (outAlpha < 96) {
            outAlpha = 0;
        }

        if (weight <= 0.0F) {
            cir.setReturnValue(outAlpha << 24);
            return;
        }

        int outRed = (int) (Math.pow(red / weight, 0.45454545454545453) * 255.0);
        int outGreen = (int) (Math.pow(green / weight, 0.45454545454545453) * 255.0);
        int outBlue = (int) (Math.pow(blue / weight, 0.45454545454545453) * 255.0);

        cir.setReturnValue(outAlpha << 24 | outRed << 16 | outGreen << 8 | outBlue);
    }
}
