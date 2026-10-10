package net.caffeinemc.mods.sodium.mixin.features.textures.animations.tracking;

import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ItemRenderer.class)
public class MixinItemRenderer {
    @Inject(method = "renderQuads", at = @At("HEAD"))
    private void preRenderQuads(BufferBuilder bufferBuilder, List<BakedQuad> quads, int color, ItemStack item, CallbackInfo ci) {
        for (int i = 0; i < quads.size(); i++) {
            TextureAtlasSprite sprite = ((BakedQuadView) quads.get(i)).getSprite();

            if (sprite != null && SpriteUtil.INSTANCE.hasAnimation(sprite)) {
                SpriteUtil.INSTANCE.markSpriteActive(sprite);
            }
        }
    }
}
