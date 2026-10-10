package net.caffeinemc.mods.sodium.fabric.render;

import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.caffeinemc.mods.sodium.client.model.color.ColorProviderRegistry;
import net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider;
import net.caffeinemc.mods.sodium.client.model.quad.blender.BlendedColorProvider;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.FluidRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.helper.ColorHelper;
import net.caffeinemc.mods.sodium.client.services.FluidRendererFactory;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.biome.ColorResolver;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidModel;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRendering;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.impl.client.rendering.fluid.FluidRenderingRegistryImpl;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import org.jspecify.annotations.Nullable;

public class FluidRendererImpl extends FluidRenderer {
    private final ColorProviderRegistry colorProviderRegistry;
    private final DefaultFluidRenderer defaultRenderer;
    private final DefaultRenderContext defaultContext;

    public FluidRendererImpl(ColorProviderRegistry colorProviderRegistry, LightPipelineProvider lighters) {
        this.colorProviderRegistry = colorProviderRegistry;
        this.defaultRenderer = new DefaultFluidRenderer(lighters);
        this.defaultContext = new DefaultRenderContext();
    }

    @Override
    public void render(LevelSlice level, BlockState blockState, BlockState fluidState, BlockPos blockPos, BlockPos offset, TranslucentGeometryCollector collector, ChunkBuildBuffers buffers) {
        Block fluid = fluidState.getBlock();
        var material = DefaultMaterials.forChunkLayer(fluid.getRenderLayer());
        var meshBuilder = buffers.get(material);

        FluidRenderHandler handler = FluidRenderingRegistry.getOverride(fluid);
        boolean hasModOverride = handler != null;

        this.defaultContext.setUp(this.colorProviderRegistry, this.defaultRenderer, level, blockState, fluidState, blockPos, offset, collector, meshBuilder, material, hasModOverride);

        try {
            if (!hasModOverride) {
                this.defaultContext.renderDirect();
                return;
            }

            int originX = blockPos.getX() - offset.getX();
            int originY = blockPos.getY() - offset.getY();
            int originZ = blockPos.getZ() - offset.getZ();

            BufferBuilder output = meshBuilder.asFallbackVertexConsumer(material, collector, originX, originY, originZ);

            try {
                FluidRendering.render(handler, level, blockPos, output, blockState, this.defaultContext);
            } finally {
                meshBuilder.flushFallbackVertexConsumer();
            }
        } finally {
            this.defaultContext.clear();
        }
    }

    private static class DefaultRenderContext implements FluidRendering.DefaultRenderer {
        private DefaultFluidRenderer renderer;
        private LevelSlice level;
        private BlockState blockState;
        private BlockState fluidState;
        private BlockPos blockPos;
        private BlockPos offset;
        private TranslucentGeometryCollector collector;
        private ChunkModelBuilder meshBuilder;
        private Material material;
        private ColorProviderRegistry colorProviderRegistry;
        private boolean hasModOverride;

        public void setUp(ColorProviderRegistry colorProviderRegistry, DefaultFluidRenderer renderer, LevelSlice level, BlockState blockState, BlockState fluidState, BlockPos blockPos, BlockPos offset, TranslucentGeometryCollector collector, ChunkModelBuilder meshBuilder, Material material, boolean hasModOverride) {
            this.colorProviderRegistry = colorProviderRegistry;
            this.renderer = renderer;
            this.level = level;
            this.blockState = blockState;
            this.fluidState = fluidState;
            this.blockPos = blockPos;
            this.offset = offset;
            this.collector = collector;
            this.meshBuilder = meshBuilder;
            this.material = material;
            this.hasModOverride = hasModOverride;
        }

        public void clear() {
            this.renderer = null;
            this.level = null;
            this.blockState = null;
            this.fluidState = null;
            this.blockPos = null;
            this.offset = null;
            this.collector = null;
            this.meshBuilder = null;
            this.material = null;
            this.hasModOverride = false;
        }

        @Nullable
        public ColorProvider<BlockState> getColorProvider(Block fluid, @Nullable FluidModel model) {
            var override = this.colorProviderRegistry.getFluidColorProvider(fluid);

            if (override != null && (!this.hasModOverride || model == null || model.tintSource() == FluidRenderingRegistryImpl.WATER_TINT)) {
                return override;
            }

            if (model == null) {
                return null;
            }

            return FabricColorProviders.adapt(model.tintSource());
        }

        public void renderDirect() {
            Block fluid = this.fluidState.getBlock();
            TextureAtlasSprite[] sprites = FluidRenderingRegistryImpl.getSprites(fluid);

            if (sprites == null) {
                sprites = FluidRenderingRegistryImpl.getSprites(fluid.getMaterial() == net.minecraft.block.material.Material.LAVA ? Blocks.LAVA : Blocks.WATER);
            }

            if (sprites == null) {
                return;
            }

            FluidModel model = FluidRenderingRegistry.getModel(fluid);

            this.renderer.render(this.level, this.blockState, this.blockPos, this.offset, this.collector, this.meshBuilder, this.material,
                    this.getColorProvider(fluid, model), sprites);
        }

        @Override
        public void render(FluidRenderHandler handler, WorldView level, BlockPos pos, BufferBuilder output, BlockState blockState) {
            this.meshBuilder.flushFallbackVertexConsumer();
            this.renderDirect();
        }
    }

    public static class FabricFactory implements FluidRendererFactory {
        @Override
        public FluidRenderer createPlatformFluidRenderer(ColorProviderRegistry colorRegistry, LightPipelineProvider lightPipelineProvider) {
            return new FluidRendererImpl(colorRegistry, lightPipelineProvider);
        }

        @Override
        public BlendedColorProvider<BlockState> getWaterColorProvider() {
            return new BlendedColorProvider<>() {
                @Override
                protected int getColor(LevelSlice slice, BlockState state, BlockPos pos) {
                    return ColorHelper.makeOpaqueIfTransparent(slice.getBlockTint(pos, ColorResolver.WATER));
                }
            };
        }

        @Override
        public BlendedColorProvider<BlockState> getWaterBlockColorProvider() {
            return new BlendedColorProvider<>() {
                @Override
                protected int getColor(LevelSlice slice, BlockState state, BlockPos pos) {
                    return ColorHelper.makeOpaqueIfTransparent(slice.getBlockTint(pos, ColorResolver.WATER));
                }
            };
        }
    }
}
