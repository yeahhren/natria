package net.caffeinemc.mods.sodium.client.world.biome;

import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.cloned.ChunkRenderContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.biome.Biome;

public class LevelBiomeSlice {
    private static final int SIZE = 3 * 16;

    // Arrays are in ZX order
    private final Biome[] biomes = new Biome[SIZE * SIZE];

    private int blockX, blockZ;

    public void update(ClientWorld level, ChunkRenderContext context) {
        this.blockX = context.getOrigin().minBlockX() - 16;
        this.blockZ = context.getOrigin().minBlockZ() - 16;

        for (int sectionX = 0; sectionX < 3; sectionX++) {
            for (int sectionZ = 0; sectionZ < 3; sectionZ++) {
                this.copyColumnBiomeData(context, sectionX, sectionZ);
            }
        }
    }

    private void copyColumnBiomeData(ChunkRenderContext context, int sectionX, int sectionZ) {
        var section = context.getSections()[LevelSlice.getLocalSectionIndex(sectionX, 1, sectionZ)];
        byte[] biomeData = section.getBiomeData();

        for (int relZ = 0; relZ < 16; relZ++) {
            for (int relX = 0; relX < 16; relX++) {
                Biome biome = Biome.byId(biomeData[relZ << 4 | relX] & 0xFF);

                this.biomes[dataArrayIndex((sectionX << 4) + relX, (sectionZ << 4) + relZ)] = biome != null ? biome : Biome.PLAINS;
            }
        }
    }

    public Biome getBiome(int blockX, int blockZ) {
        int x = blockX - this.blockX;
        int z = blockZ - this.blockZ;

        if (x < 0 || x >= SIZE || z < 0 || z >= SIZE) {
            return Biome.PLAINS;
        }

        return this.biomes[dataArrayIndex(x, z)];
    }

    private static int dataArrayIndex(int x, int z) {
        return (z * SIZE) + x;
    }
}
