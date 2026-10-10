package net.caffeinemc.mods.sodium.client.render.frapi;

import net.caffeinemc.mods.sodium.client.render.frapi.wrapper.ExtendedMutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.services.PlatformModelEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.Random;
import net.minecraft.world.WorldView;
import net.minecraft.block.state.BlockState;

import java.util.function.Predicate;

public class FRAPIEmitter implements PlatformModelEmitter {
    @Override
    public void emitModel(BakedModel model, Predicate<Direction> cullTest, MutableQuadViewImpl quad, Random random, WorldView blockView, BlockPos pos, BlockState state, Bufferer defaultBuffer) {
        ((FabricBlockStateModel) model).emitQuads(((ExtendedMutableQuadViewImpl) quad).getWrapper(), blockView, pos, state, random, cullTest);
    }
}
