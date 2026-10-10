package net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.chest;

import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;

import java.util.Map;

public class ChestSprites {
    public static final int NORMAL = 0;
    public static final int TRAPPED = 1;
    public static final int CHRISTMAS = 2;
    public static final int ENDER = 3;

    private static final String[] SINGLE_NAMES = {
            "minecraft:entity/chest/normal",
            "minecraft:entity/chest/trapped",
            "minecraft:entity/chest/christmas",
            "minecraft:entity/chest/ender"
    };

    private static final String[] DOUBLE_NAMES = {
            "minecraft:entity/chest/normal_double",
            "minecraft:entity/chest/trapped_double",
            "minecraft:entity/chest/christmas_double",
            null
    };

    private static volatile PaddedSprite[] singles = new PaddedSprite[SINGLE_NAMES.length];
    private static volatile PaddedSprite[] doubles = new PaddedSprite[DOUBLE_NAMES.length];

    public static void register(Map<String, TextureAtlasSprite> sprites) {
        for (String name : SINGLE_NAMES) {
            sprites.put(name, new PaddedSprite(name));
        }

        for (String name : DOUBLE_NAMES) {
            if (name != null) {
                sprites.put(name, new PaddedSprite(name));
            }
        }
    }

    public static void resolve(TextureAtlas atlas) {
        singles = resolve(atlas, SINGLE_NAMES);
        doubles = resolve(atlas, DOUBLE_NAMES);
    }

    private static PaddedSprite[] resolve(TextureAtlas atlas, String[] names) {
        PaddedSprite[] sprites = new PaddedSprite[names.length];
        TextureAtlasSprite missing = atlas.getMissingSprite();

        for (int i = 0; i < names.length; i++) {
            if (names[i] == null) {
                continue;
            }

            TextureAtlasSprite sprite = atlas.getSprite(names[i]);

            if (sprite != missing && sprite instanceof PaddedSprite padded) {
                sprites[i] = padded;
            }
        }

        return sprites;
    }

    public static PaddedSprite get(int type, boolean large) {
        return (large ? doubles : singles)[type];
    }
}
