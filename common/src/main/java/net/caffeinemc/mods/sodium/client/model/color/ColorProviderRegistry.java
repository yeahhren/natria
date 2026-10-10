package net.caffeinemc.mods.sodium.client.model.color;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.caffeinemc.mods.sodium.client.services.FluidRendererFactory;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.state.BlockState;


// TODO: Make the registry a global somewhere that is only initialized once after content load
public class ColorProviderRegistry {
    private final Reference2ReferenceMap<Block, ColorProvider<BlockState>> blocks = new Reference2ReferenceOpenHashMap<>();
    private final Reference2ReferenceMap<Block, ColorProvider<BlockState>> fluids = new Reference2ReferenceOpenHashMap<>();

    public ColorProviderRegistry() {
        this.installOverrides();
    }

    // TODO: Allow mods to install their own color resolvers here
    private void installOverrides() {
        this.registerBlocks(DefaultColorProviders.GrassColorProvider.BLOCKS,
                Blocks.GRASS);

        this.registerBlocks(DefaultColorProviders.DoublePlantColorProvider.BLOCKS,
                Blocks.DOUBLE_PLANT);

        this.registerBlocks(DefaultColorProviders.LeavesColorProvider.BLOCKS,
                Blocks.LEAVES, Blocks.LEAVES2);

        this.registerBlocks(FluidRendererFactory.getInstance().getWaterBlockColorProvider(),
                Blocks.WATER, Blocks.FLOWING_WATER);

        this.registerFluids(FluidRendererFactory.getInstance().getWaterColorProvider(),
                Blocks.WATER, Blocks.FLOWING_WATER);
    }

    private void registerBlocks(ColorProvider<BlockState> provider, Block... blocks) {
        for (var block : blocks) {
            this.blocks.put(block, provider);
        }
    }

    private void registerFluids(ColorProvider<BlockState> provider, Block... fluids) {
        for (var fluid : fluids) {
            this.fluids.put(fluid, provider);
        }
    }

    public ColorProvider<BlockState> getColorProvider(Block block) {
        ColorProvider<BlockState> provider = this.blocks.get(block);

        return provider != null ? provider : DefaultColorProviders.adapt();
    }

    public ColorProvider<BlockState> getFluidColorProvider(Block fluid) {
        return this.fluids.get(fluid);
    }
}
