package net.caffeinemc.mods.sodium.client.model.color;

import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.blender.BlendedColorProvider;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.biome.ColorResolver;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoublePlantBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PlanksBlock;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.world.color.FoliageColors;
import net.minecraft.util.math.BlockPos;

import java.util.Arrays;

public class DefaultColorProviders {
    public static ColorProvider<BlockState> adapt() {
        return VanillaAdapter.INSTANCE;
    }

    public static class GrassColorProvider<T> extends BlendedColorProvider<T> {
        public static final ColorProvider<BlockState> BLOCKS = new GrassColorProvider<>();

        private GrassColorProvider() {

        }

        @Override
        protected int getColor(LevelSlice slice, T state, BlockPos pos) {
            return 0xFF000000 | slice.getBlockTint(pos, ColorResolver.GRASS);
        }
    }

    public static class FoliageColorProvider<T> extends BlendedColorProvider<T> {
        public static final ColorProvider<BlockState> BLOCKS = new FoliageColorProvider<>();

        private FoliageColorProvider() {

        }

        @Override
        protected int getColor(LevelSlice slice, T state, BlockPos pos) {
            return 0xFF000000 | slice.getBlockTint(pos, ColorResolver.FOLIAGE);
        }
    }

    public static class LeavesColorProvider extends BlendedColorProvider<BlockState> {
        public static final ColorProvider<BlockState> BLOCKS = new LeavesColorProvider();

        private LeavesColorProvider() {

        }

        @Override
        protected int getColor(LevelSlice slice, BlockState state, BlockPos pos) {
            if (state.getBlock() == Blocks.LEAVES) {
                PlanksBlock.Variant variant = state.get(LeavesBlock.VARIANT);

                if (variant == PlanksBlock.Variant.SPRUCE) {
                    return 0xFF000000 | FoliageColors.getSpruceColor();
                }

                if (variant == PlanksBlock.Variant.BIRCH) {
                    return 0xFF000000 | FoliageColors.getBirchColor();
                }
            }

            return 0xFF000000 | slice.getBlockTint(pos, ColorResolver.FOLIAGE);
        }
    }

    public static class DoublePlantColorProvider extends BlendedColorProvider<BlockState> {
        public static final ColorProvider<BlockState> BLOCKS = new DoublePlantColorProvider();

        private DoublePlantColorProvider() {

        }

        @Override
        protected int getColor(LevelSlice slice, BlockState state, BlockPos pos) {
            DoublePlantBlock.Variant variant = state.getBlock() == Blocks.DOUBLE_PLANT ? state.get(DoublePlantBlock.VARIANT) : DoublePlantBlock.Variant.FERN;

            if (variant != DoublePlantBlock.Variant.GRASS && variant != DoublePlantBlock.Variant.FERN) {
                return 0xFFFFFFFF;
            }

            return 0xFF000000 | slice.getBlockTint(pos, ColorResolver.GRASS);
        }
    }

    private static class VanillaAdapter implements ColorProvider<BlockState> {
        private static final VanillaAdapter INSTANCE = new VanillaAdapter();

        @Override
        public void getColors(LevelSlice slice, BlockPos pos, BlockPos.Mutable scratchPos, BlockState state, ModelQuadView quad, int[] output, boolean smooth) {
            Arrays.fill(output, 0xFF000000 | state.getBlock().getColorTint(slice, pos, quad.getTintIndex()));
        }
    }
}
