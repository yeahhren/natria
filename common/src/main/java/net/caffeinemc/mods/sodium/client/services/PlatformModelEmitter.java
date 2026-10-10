package net.caffeinemc.mods.sodium.client.services;

import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.minecraft.world.WorldView;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.Random;
import net.minecraft.block.state.BlockState;

import java.util.function.Consumer;
import java.util.function.Predicate;

public interface PlatformModelEmitter {
    PlatformModelEmitter INSTANCE = Services.loadConditionalOr(PlatformModelEmitterProvider.class, DefaultModelEmitter::new);

    static PlatformModelEmitter getInstance() {
        return INSTANCE;
    }

    void emitModel(BakedModel model, Predicate<Direction> cullTest, MutableQuadViewImpl quad, Random random, WorldView blockView, BlockPos pos, BlockState state, Bufferer defaultBuffer);

    @FunctionalInterface
    interface Bufferer {
        void emit(BakedModel part, Predicate<Direction> cullTest, Consumer<MutableQuadViewImpl> emitter);
    }
}
