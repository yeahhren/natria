package net.caffeinemc.mods.sodium.mixin.features.textures.scan;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.TextureAtlasSpriteExtension;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TextureAtlasSprite.class)
public class MixinTextureAtlasSprite implements TextureAtlasSpriteExtension {
    @Override
    public boolean sodium$hasUnknownImageContents() {
        return ((Object) this).getClass() != TextureAtlasSprite.class;
    }
}
