package net.caffeinemc.mods.sodium.client.render.frapi;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.WorldView;

import java.util.Random;
import java.util.function.Predicate;

public class ModelOverrides {
    private static final ClassValue<Boolean> BLOCK_QUADS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return overrides(type, "emitQuads", QuadEmitter.class, WorldView.class, BlockPos.class, BlockState.class, Random.class, Predicate.class);
        }
    };

    private static final ClassValue<Boolean> ITEM_QUADS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return overrides(type, "emitItemQuads", QuadEmitter.class, ItemStack.class, Random.class);
        }
    };

    private static boolean overrides(Class<?> type, String name, Class<?>... parameters) {
        try {
            return type.getMethod(name, parameters).getDeclaringClass() != FabricBlockStateModel.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    public static boolean overridesBlockQuads(BakedModel model) {
        return BLOCK_QUADS.get(model.getClass());
    }

    public static boolean overridesItemQuads(BakedModel model) {
        return ITEM_QUADS.get(model.getClass());
    }
}
