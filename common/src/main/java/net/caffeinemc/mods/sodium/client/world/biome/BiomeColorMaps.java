package net.caffeinemc.mods.sodium.client.world.biome;

import net.caffeinemc.mods.sodium.mixin.features.world.biome.MixinFoliageColors;
import net.caffeinemc.mods.sodium.mixin.features.world.biome.MixinGrassColors;

public class BiomeColorMaps {
    private static final int WIDTH = 256;
    private static final int HEIGHT = 256;

    private static final int INVALID_INDEX = -1;

    private static final int INVALID_GRASS_COLOR = -65281;

    public static int getGrassColor(int index) {
        int[] pixels = MixinGrassColors.sodium$getColors();

        if (index == INVALID_INDEX || index >= pixels.length) {
            return INVALID_GRASS_COLOR;
        }

        return pixels[index];
    }

    public static int getFoliageColor(int index) {
        return MixinFoliageColors.sodium$getColors()[index];
    }

    public static int getIndex(double temperature, double humidity) {
        humidity *= temperature;

        int x = (int) ((1.0D - temperature) * 255.0D);
        int y = (int) ((1.0D - humidity) * 255.0D);

        return (y << 8) | x;
    }
}
