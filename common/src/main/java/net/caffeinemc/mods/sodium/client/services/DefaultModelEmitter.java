package net.caffeinemc.mods.sodium.client.services;

import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.minecraft.world.WorldView;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.Random;
import net.minecraft.block.state.BlockState;

import java.util.function.Predicate;

public class DefaultModelEmitter implements PlatformModelEmitter {
    @Override
    public void emitModel(BakedModel model, Predicate<Direction> cullTest, MutableQuadViewImpl quad, Random random, WorldView blockView, BlockPos pos, BlockState state, Bufferer defaultBuffer) {
        defaultBuffer.emit(model, cullTest, MutableQuadViewImpl::emitDirectly);
    }
}
