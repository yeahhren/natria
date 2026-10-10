package net.caffeinemc.mods.sodium.client.world.cloned;

import it.unimi.dsi.fastutil.ints.Int2ReferenceMap;
import it.unimi.dsi.fastutil.ints.Int2ReferenceMaps;
import it.unimi.dsi.fastutil.ints.Int2ReferenceOpenHashMap;
import net.caffeinemc.mods.sodium.client.services.*;
import net.caffeinemc.mods.sodium.client.util.BoundingBox;
import net.caffeinemc.mods.sodium.client.util.SectionPos;
import net.caffeinemc.mods.sodium.client.util.iterator.WrappedIterator;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.SodiumAuxiliaryLightManager;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.WorldChunkSection;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public class ClonedChunkSection {
    private final SectionPos pos;

    private final @Nullable Int2ReferenceMap<BlockEntity> blockEntityMap;
    private final @Nullable Int2ReferenceMap<Object> blockEntityRenderDataMap;

    private final @Nullable byte[][] lightDataArrays;
    private final boolean hasSkyLight;
    private final int[] heightMap;
    private final @Nullable SodiumAuxiliaryLightManager auxLightManager;

    private final char @Nullable [] blockData;

    private final byte[] biomeData;
    private final SodiumModelDataContainer modelMap;

    private long lastUsedTimestamp = Long.MAX_VALUE;

    public ClonedChunkSection(World level, WorldChunk chunk, @Nullable WorldChunkSection section, SectionPos pos) {
        this.pos = pos;

        char[] blockData = null;

        Int2ReferenceMap<BlockEntity> blockEntityMap = null;
        Int2ReferenceMap<Object> blockEntityRenderDataMap = null;
        SodiumModelDataContainer modelMap = PlatformModelAccess.getInstance().getModelDataContainer(level, pos);
        this.auxLightManager = PlatformLevelAccess.INSTANCE.getLightManager(chunk, pos);

        if (section != null) {
            if (!section.isEmpty()) {
                blockData = section.getBlockStates().clone();
                blockEntityMap = tryCopyBlockEntities(chunk, pos);
                if (blockEntityMap != null && PlatformBlockAccess.getInstance().platformHasBlockData()) {
                    blockEntityRenderDataMap = copyBlockEntityRenderData(level, blockEntityMap);
                }
            }
        }

        this.blockData = blockData;
        this.biomeData = copyBiomeData(level, chunk);
        this.modelMap = modelMap;

        this.blockEntityMap = blockEntityMap;
        this.blockEntityRenderDataMap = blockEntityRenderDataMap;

        this.hasSkyLight = !level.dimension.hasNoSky();
        this.heightMap = chunk.getHeightMap().clone();
        this.lightDataArrays = copyLightData(section, this.hasSkyLight);
    }

    private static byte[] copyBiomeData(World level, WorldChunk chunk) {
        byte[] biomes = chunk.getBiomes().clone();
        BlockPos.Mutable pos = null;

        for (int i = 0; i < biomes.length; i++) {
            if ((biomes[i] & 0xFF) == 0xFF) {
                if (pos == null) {
                    pos = new BlockPos.Mutable();
                }

                pos.set((chunk.chunkX << 4) + (i & 15), 0, (chunk.chunkZ << 4) + (i >> 4));
                Biome biome = chunk.getBiome(pos, level.dimension.getBiomeSource());
                biomes[i] = (byte) (biome.id & 0xFF);
            }
        }

        return biomes;
    }

    private static byte @Nullable [][] copyLightData(@Nullable WorldChunkSection section, boolean hasSkyLight) {
        if (section == null) {
            return null;
        }

        var arrays = new byte[2][];
        arrays[LightType.BLOCK.ordinal()] = section.getBlockLightStorage().getData().clone();

        if (hasSkyLight && section.getSkyLightStorage() != null) {
            arrays[LightType.SKY.ordinal()] = section.getSkyLightStorage().getData().clone();
        }

        return arrays;
    }

    @Nullable
    private static Int2ReferenceMap<BlockEntity> tryCopyBlockEntities(WorldChunk chunk, SectionPos chunkCoord) {
        try {
            // Some mods are violating memory safety, and the block entity iterator occasionally returns garbage results
            // or otherwise throws exceptions because of this. To better diagnose these crashes, wrap the iterator
            // so that we can handle any uncaught exceptions with the following special case.
            return copyBlockEntities(chunk, chunkCoord);
        } catch (WrappedIterator.Exception t) {
            throw new RuntimeException("Failed to iterate block entities! This is *very likely* the fault of " +
                                       "another misbehaving mod, not Natria. Please check your mods list.", t);
        }
    }

    @Nullable
    private static Int2ReferenceMap<BlockEntity> copyBlockEntities(WorldChunk chunk, SectionPos chunkCoord) {
        BoundingBox box = new BoundingBox(chunkCoord.minBlockX(), chunkCoord.minBlockY(), chunkCoord.minBlockZ(),
                chunkCoord.maxBlockX(), chunkCoord.maxBlockY(), chunkCoord.maxBlockZ());

        Int2ReferenceOpenHashMap<BlockEntity> blockEntities = null;

        // Catch exceptions thrown by the iterator and handle them specially via the wrapped exception type
        var it = WrappedIterator.create(chunk.getBlockEntities().entrySet());

        // Copy the block entities from the chunk into our cloned section
        while (it.hasNext()) {
            var entry = it.next();
            var pos = entry.getKey();
            var entity = entry.getValue();

            if (box.isInside(pos)) {
                if (blockEntities == null) {
                    blockEntities = new Int2ReferenceOpenHashMap<>();
                }

                blockEntities.put(LevelSlice.getLocalBlockIndex(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15), entity);
            }
        }

        if (blockEntities != null) {
            blockEntities.trim();
        }

        return blockEntities;
    }

    @Nullable
    private static Int2ReferenceMap<Object> copyBlockEntityRenderData(World level, Int2ReferenceMap<BlockEntity> blockEntities) {
        Int2ReferenceOpenHashMap<Object> blockEntityRenderDataMap = null;

        // Retrieve any render data after we have copied all block entities, as this will call into the code of
        // other mods. This could potentially result in the chunk being modified, which would cause problems if we
        // were iterating over any data in that chunk.
        // See https://github.com/CaffeineMC/sodium/issues/942 for more info.
        for (var entry : Int2ReferenceMaps.fastIterable(blockEntities)) {
            Object data = PlatformLevelAccess.getInstance().getBlockEntityData(entry.getValue());

            if (data != null) {
                if (blockEntityRenderDataMap == null) {
                    blockEntityRenderDataMap = new Int2ReferenceOpenHashMap<>();
                }

                blockEntityRenderDataMap.put(entry.getIntKey(), data);
            }
        }

        if (blockEntityRenderDataMap != null) {
            blockEntityRenderDataMap.trim();
        }

        return blockEntityRenderDataMap;
    }

    public SectionPos getPosition() {
        return this.pos;
    }

    public char @Nullable [] getBlockData() {
        return this.blockData;
    }

    public byte[] getBiomeData() {
        return this.biomeData;
    }

    public @Nullable Int2ReferenceMap<BlockEntity> getBlockEntityMap() {
        return this.blockEntityMap;
    }

    public @Nullable Int2ReferenceMap<Object> getBlockEntityRenderDataMap() {
        return this.blockEntityRenderDataMap;
    }

    public SodiumModelDataContainer getModelMap() {
        return this.modelMap;
    }

    public boolean isPresent() {
        return this.lightDataArrays != null;
    }

    public boolean hasSkyLight() {
        return this.hasSkyLight;
    }

    public int[] getHeightMap() {
        return this.heightMap;
    }

    public byte @Nullable [] getLightArray(LightType lightType) {
        return this.lightDataArrays == null ? null : this.lightDataArrays[lightType.ordinal()];
    }

    public long getLastUsedTimestamp() {
        return this.lastUsedTimestamp;
    }

    public void setLastUsedTimestamp(long timestamp) {
        this.lastUsedTimestamp = timestamp;
    }

    public SodiumAuxiliaryLightManager getAuxLightManager() {
        return this.auxLightManager;
    }
}
