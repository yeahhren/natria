package net.caffeinemc.mods.sodium.client.world.biome;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

public interface ColorResolver {
    ColorResolver GRASS = Biome::getGrassColor;
    ColorResolver FOLIAGE = Biome::getFoliageColor;
    ColorResolver WATER = (biome, pos) -> biome.waterFogColor;

    int getColor(Biome biome, BlockPos pos);
}
