package net.caffeinemc.mods.sodium.fabric.level;

import net.caffeinemc.mods.sodium.client.services.PlatformLevelAccess;
import net.caffeinemc.mods.sodium.client.util.SectionPos;
import net.caffeinemc.mods.sodium.client.world.SodiumAuxiliaryLightManager;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.world.chunk.WorldChunk;
import org.jspecify.annotations.Nullable;

public class FabricLevelAccess implements PlatformLevelAccess {
    @Override
    public @Nullable Object getBlockEntityData(BlockEntity blockEntity) {
        return ((RenderDataBlockEntity) blockEntity).getRenderData();
    }

    @Override
    public @Nullable SodiumAuxiliaryLightManager getLightManager(WorldChunk chunk, SectionPos pos) {
        return null;
    }
}
