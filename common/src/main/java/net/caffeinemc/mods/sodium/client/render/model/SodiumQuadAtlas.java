package net.caffeinemc.mods.sodium.client.render.model;

import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.resource.Identifier;

public enum SodiumQuadAtlas {
    BLOCK,
    ITEM;

    public static SodiumQuadAtlas of(Identifier atlasTextureId) {
        if (atlasTextureId.equals(TextureAtlas.BLOCKS_LOCATION)) {
            return BLOCK;
        } else {
            return null;
        }
    }
}
