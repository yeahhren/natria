package net.caffeinemc.mods.sodium.fabric.level;

import net.caffeinemc.mods.sodium.client.services.PlatformLevelRenderHooks;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.client.render.Culler;
import net.minecraft.client.render.block.BlockLayer;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Matrix4f;

import java.util.List;
import java.util.function.Function;

public class FabricLevelRenderHooks implements PlatformLevelRenderHooks {
    @Override
    public void runChunkLayerEvents(BlockLayer renderLayer, World level, WorldRenderer levelRenderer, Matrix4f modelMatrix, Matrix4f projectionMatrix, int ticks, Entity camera, Culler cullingFrustum) {

    }

    @Override
    public List<?> retrieveChunkMeshAppenders(World level, BlockPos origin) {
        return List.of();
    }

    @Override
    public void runChunkMeshAppenders(List<?> renderers, Function<BlockLayer, BufferBuilder> typeToConsumer, LevelSlice slice, BlockPos origin) {

    }
}
