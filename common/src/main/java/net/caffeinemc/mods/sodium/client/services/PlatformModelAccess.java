package net.caffeinemc.mods.sodium.client.services;

import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.minecraft.world.WorldView;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.caffeinemc.mods.sodium.client.util.SectionPos;
import java.util.Random;
import net.minecraft.world.World;
import net.minecraft.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.List;

public interface PlatformModelAccess {
    PlatformModelAccess INSTANCE = Services.load(PlatformModelAccess.class);

    static PlatformModelAccess getInstance() {
        return INSTANCE;
    }

    /**
     * Returns a list of quads used by this model.
     * @param level The level slice.
     * @param pos The position of the block being rendered.
     * @param model The {@code BakedModel} currently being drawn.
     * @param state The block state of the current block.
     * @param face The current face of the block being rendered, or null if rendering unassigned quads.
     * @param random The random source used by the current block renderer.
     * @return The list of quads used by the model.
     */
    List<BakedQuad> getQuads(WorldView level, BlockPos pos, BakedModel model, BlockState state, Direction face, Random random);

    /**
     * Gets the container holding model data for this chunk. <b>This operation is not thread safe.</b>
     * @param level The current vanilla Level.
     * @param sectionPos The current chunk position.
     * @return The model data container for this section
     */
    SodiumModelDataContainer getModelDataContainer(World level, SectionPos sectionPos);

    /**
     * Should not use. <b>Use {@code SodiumModelData.EMPTY} instead.</b>
     * @return The empty model data for this platform.
     */
    @ApiStatus.Internal
    SodiumModelData getEmptyModelData();

    

    @Nullable
    ColorProvider<BlockState> createMutableColorProvider();
}
