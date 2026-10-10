package net.caffeinemc.mods.sodium.mixin.features.render.block_entity.sign;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.SignTextCache;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.SignTextCacheHolder;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.block.entity.SignRenderer;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(SignRenderer.class)
public class MixinSignRenderer {
    @WrapOperation(method = "render(Lnet/minecraft/block/entity/SignBlockEntity;DDDFI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderUtils;wrapText(Lnet/minecraft/text/Text;ILnet/minecraft/client/render/TextRenderer;ZZ)Ljava/util/List;"))
    private List<Text> cacheWrappedLine(Text text, int width, TextRenderer textRenderer, boolean trimSpace, boolean forceTextColor, Operation<List<Text>> original,
                                        @Local(argsOnly = true) SignBlockEntity sign) {
        int line = sodium$indexOf(sign.lines, text);
        SignTextCache cache = ((SignTextCacheHolder) sign).sodium$getTextCache();
        List<Text> wrapped = cache.getWrapped(line, text);

        if (wrapped == null) {
            wrapped = original.call(text, width, textRenderer, trimSpace, forceTextColor);
            cache.putWrapped(line, text, wrapped);
        }

        return wrapped;
    }

    @WrapOperation(method = "render(Lnet/minecraft/block/entity/SignBlockEntity;DDDFI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;getFormattedString()Ljava/lang/String;"))
    private String cacheFormattedLine(Text text, Operation<String> original, @Local(argsOnly = true) SignBlockEntity sign) {
        String formatted = ((SignTextCacheHolder) sign).sodium$getTextCache().getFormatted(text);

        return formatted != null ? formatted : original.call(text);
    }

    @WrapOperation(method = "render(Lnet/minecraft/block/entity/SignBlockEntity;DDDFI)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderer;getWidth(Ljava/lang/String;)I"))
    private int cacheLineWidth(TextRenderer textRenderer, String text, Operation<Integer> original, @Local(argsOnly = true) SignBlockEntity sign) {
        SignTextCache cache = ((SignTextCacheHolder) sign).sodium$getTextCache();
        int width = cache.getWidth(text);

        if (width < 0) {
            width = original.call(textRenderer, text);

            if (width >= 0) {
                cache.putWidth(text, width);
            }
        }

        return width;
    }

    @Unique
    private static int sodium$indexOf(Text[] lines, Text text) {
        for (int i = 0; i < lines.length; i++) {
            if (lines[i] == text) {
                return i;
            }
        }

        return -1;
    }
}
