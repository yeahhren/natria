package net.caffeinemc.mods.sodium.client.render.chunk.terrain;

import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.block.BlockLayer;
import net.minecraft.client.render.texture.TextureAtlas;

import java.util.Locale;

public class TerrainRenderPass {
    @Deprecated(forRemoval = true)
    private final BlockLayer renderType;

    private final boolean isTranslucent;
    private final boolean fragmentDiscard;

    public TerrainRenderPass(BlockLayer renderType, boolean isTranslucent, boolean allowFragmentDiscard) {
        this.renderType = renderType;

        this.isTranslucent = isTranslucent;
        this.fragmentDiscard = allowFragmentDiscard;
    }

    public boolean isTranslucent() {
        return this.isTranslucent;
    }

    public boolean supportsFragmentDiscard() {
        return this.fragmentDiscard;
    }

    private static final GpuTextureView BLOCK_ATLAS = GpuTextureView.of(() -> Minecraft.getInstance().getTextureManager().get(TextureAtlas.BLOCKS_LOCATION).getGlId());

    public String getName() {
        return this.renderType.name().toLowerCase(Locale.ROOT);
    }

    public GpuTextureView getAtlas() {
        return BLOCK_ATLAS;
    }
}
