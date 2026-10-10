package net.caffeinemc.mods.sodium.mixin.features.textures.animations.tracking;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.minecraft.client.gui.GameGui;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameGui.class)
public class MixinGameGui {
    @ModifyExpressionValue(method = "renderNauseaOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resource/model/BlockModelShaper;getParticleIcon(Lnet/minecraft/block/state/BlockState;)Lnet/minecraft/client/render/texture/TextureAtlasSprite;"))
    private TextureAtlasSprite preDrawPortalSprite(TextureAtlasSprite sprite) {
        if (sprite != null) {
            SpriteUtil.INSTANCE.markSpriteActive(sprite);
        }

        return sprite;
    }
}
