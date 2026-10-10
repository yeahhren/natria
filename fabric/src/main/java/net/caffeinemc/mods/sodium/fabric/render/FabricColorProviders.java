package net.caffeinemc.mods.sodium.fabric.render;

import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.render.helper.ColorHelper;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidTintSource;
import net.minecraft.block.state.BlockState;
import net.minecraft.util.math.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

public class FabricColorProviders {
    public static ColorProvider<BlockState> adapt(@Nullable FluidTintSource handler) {
        return new FabricFluidAdapter(handler);
    }

    private static class FabricFluidAdapter implements ColorProvider<BlockState> {
        private final @Nullable FluidTintSource handler;

        public FabricFluidAdapter(@Nullable FluidTintSource handler) {
            this.handler = handler;
        }

        @Override
        public void getColors(LevelSlice slice, BlockPos pos, BlockPos.Mutable scratchPos, BlockState state, ModelQuadView quad, int[] output, boolean smooth) {
            if (this.handler == null) {
                Arrays.fill(output, -1);
                return;
            }

            var color = this.handler.colorInWorld(state, slice, pos);
            color = ColorHelper.makeOpaqueIfTransparent(color);
            Arrays.fill(output, color);
        }
    }
}
