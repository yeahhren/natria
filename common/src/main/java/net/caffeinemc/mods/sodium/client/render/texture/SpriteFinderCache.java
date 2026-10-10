package net.caffeinemc.mods.sodium.client.render.texture;

import net.minecraft.client.Minecraft;

/**
 * Caches {@link SodiumSpriteFinder}s for maximum efficiency. They must be refreshed after each resource reload.
 *
 * <p><b>This class should not be used during a resource reload</b>, as returned sprite finders may be null or outdated.
 */
public class SpriteFinderCache {
    private static SodiumSpriteFinder blockAtlasSpriteFinder;

    public static SodiumSpriteFinder forBlockAtlas() {
        if (blockAtlasSpriteFinder == null) {
            blockAtlasSpriteFinder = ((ExtendedTextureAtlas) Minecraft.getInstance().getBlocksAtlas()).sodium$getSpriteFinder();
        }

        return blockAtlasSpriteFinder;
    }

    public static SodiumSpriteFinder forItemAtlas() {
        return forBlockAtlas();
    }

    public static void resetSpriteFinder() {
        blockAtlasSpriteFinder = null;
    }

    public static void resetItemSpriteFinder() {
        blockAtlasSpriteFinder = null;
    }
}
