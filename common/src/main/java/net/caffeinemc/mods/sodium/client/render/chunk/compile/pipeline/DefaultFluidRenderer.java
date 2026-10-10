package net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.api.util.NormI8;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.model.color.ColorProvider;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.caffeinemc.mods.sodium.client.model.light.LightPipeline;
import net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuad;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadViewMutable;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFlags;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.services.PlatformBlockAccess;
import net.caffeinemc.mods.sodium.client.util.DirectionUtil;
import net.caffeinemc.mods.sodium.client.util.Mth;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.block.Block;
import net.minecraft.block.LiquidBlock;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.WorldView;
import org.jspecify.annotations.Nullable;

/**
 * The default fluid renderer implementation generates fluid geometry for each fluid block based on its fluid state, the block state, and other blocks around it.
 * <p>
 * First, preliminary culling for the six fluid faces determines whether they are visible at all. Visibility refers to a whether a face is rendered. Faces are not rendered if the neighboring block is of the same fluid type or if the face is occluded by the block it's contained in, i.e. water logging, or the neighboring block. Self-visibility refers to whether the block the fluid is inside is preventing the fluid face from rendering.
 * <p>
 * If the fluid block is not a full fluid block, the corner fluid heights are calculated from the fluid heights of the surrounding blocks. Each corner is calculated separately and takes weighted samples, which are then averaged into the final height. The fluid block itself contributes a sample, alongside directly neighboring and diagonally neighboring blocks, depending on connectivity. A sample is also taken from the diagonally neighboring block.
 * <p>
 * Before visible fluid faces are rendered into quads, they must also be tested as exposed. Exposed means that there is an open path through this face of the fluid block. This is independent of whether there's another block of this type of fluid there. The exposed test is done against the neighboring block's occlusion shape.
 * <p>
 * Visible implies self-visible implies exposed but not the other way around.
 * <p>
 * The top fluid face is additionally culled if the flooded cave heuristic determines that the fluid is within a flooded cave. Within flooded caves the downward-facing top face isn't rendered for performance and because it would look ugly.
 */
public class DefaultFluidRenderer {
    // TODO: allow this to be changed by vertex format, WARNING: make sure TQuad knows about EPSILON
    // TODO: move fluid rendering to a separate render pass and control glPolygonOffset and glDepthFunc to fix this properly
    public static final float EPSILON = 0.001f;
    private static final float ALIGNED_EQUALS_EPSILON = 0.011f;

    private static final float DISCARD_SAMPLE = -1.0f;

    private final boolean hiddenFluidCulling;
    private final boolean improvedFluidShaping;

    private final BlockPos.Mutable scratchPos = new BlockPos.Mutable();
    private final BlockPos.Mutable secondScratchPos = new BlockPos.Mutable();
    private float scratchHeight = 0.0f;
    private int scratchSamples = 0;
    private final IntList stack = new IntArrayList();
    private long visited = 0;

    private final ModelQuadViewMutable quad = new ModelQuad();

    private final LightPipeline smoothLighter;
    private final LightPipeline flatLighter;

    private final QuadLightData quadLightData = new QuadLightData();
    private final int[] quadColors = new int[4];
    private final float[] brightness = new float[4];

    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();

    public DefaultFluidRenderer(LightPipelineProvider lighters) {
        this.quad.setLightFace(Direction.UP);
        this.smoothLighter = lighters.getLighter(LightMode.SMOOTH);
        this.flatLighter = lighters.getFlatFluidLighter();

        this.hiddenFluidCulling = SodiumClientMod.options().quality.hiddenFluidCulling;
        this.improvedFluidShaping = SodiumClientMod.options().quality.improvedFluidShaping;
    }

    private static boolean isSameFluid(BlockState state, Material fluid) {
        return state.getBlock().getMaterial() == fluid;
    }

    private static boolean isSourceOfType(BlockState state, Material fluid) {
        return state.getBlock() instanceof LiquidBlock && state.getBlock().getMaterial() == fluid && state.get(LiquidBlock.LEVEL) == 0;
    }

    /**
     * Checks if a fluid face should be considered for rendering based on the neighboring block state, mirroring
     * {@code LiquidBlock#shouldRenderFace}.
     *
     * @param view    The block view for this render context
     * @param selfPos The position of the fluid
     * @param facing  The facing direction of the side to check
     * @param fluid   The fluid state
     * @return True if the fluid side facing {@param facing} is visible, otherwise false
     */
    private boolean isFullBlockFluidSideVisible(WorldView view, BlockPos selfPos, Direction facing, BlockState fluid) {
        BlockPos.Mutable otherPos = this.secondScratchPos;
        otherPos.set(selfPos.getX() + facing.getOffsetX(), selfPos.getY() + facing.getOffsetY(), selfPos.getZ() + facing.getOffsetZ());

        // perform occlusion against the neighboring block
        BlockState otherState = view.getBlockState(otherPos);

        // check for special fluid occlusion behavior
        if (PlatformBlockAccess.getInstance().shouldOccludeFluid(facing.getOpposite(), otherState, fluid)) {
            return false;
        }

        // don't render anything if the other block is the same fluid
        // NOTE: this check is already included in the default implementation of the above shouldOccludeFluid
        if (isSameFluid(otherState, fluid.getBlock().getMaterial())) {
            return false;
        }

        // the up direction doesn't do occlusion with other block shapes
        if (facing == Direction.UP) {
            return true;
        }

        return !otherState.getBlock().isSolidRender();
    }

    /**
     * Checks if a face of a fluid block with a specific height should be rendered based on the neighboring block state.
     *
     * @param world         The block view for this render context
     * @param neighborPos   The position of the neighboring block
     * @param facing        The facing direction of the side to check
     * @param height        The height of the fluid
     * @return True if the fluid side facing {@param facing} is not occluded, otherwise false
     */
    private boolean isFluidSideExposed(WorldView world, BlockPos neighborPos, Direction facing, float height) {
        // zero-height fluids don't render anything anyway
        if (height <= 0.0F) {
            return false;
        }

        // if it's an up-fluid and the height is not 1, it can't be occluded
        if (facing == Direction.UP && height < 1.0F) {
            return true;
        }

        return !world.getBlockState(neighborPos).getBlock().isSolidRender();
    }

    private boolean isSideExposedOffset(WorldView world, BlockPos originPos, Direction dir, float height) {
        this.scratchPos.set(originPos.getX() + dir.getOffsetX(), originPos.getY() + dir.getOffsetY(), originPos.getZ() + dir.getOffsetZ());
        return this.isFluidSideExposed(world, this.scratchPos, dir, height);
    }

    /**
     * Gets a fluid height sample for a specific block position for a given fluid. If the fluid is a different type and the block is solid, the sample is discarded.
     *
     * @param world    The block view for this render context
     * @param fluid    The requesting block's fluid type
     * @param blockPos The position of the block
     * @return The fluid height sample
     */
    private float sampleFluidHeight(WorldView world, Material fluid, BlockPos blockPos) {
        BlockState blockState = world.getBlockState(blockPos);

        if (isSameFluid(blockState, fluid)) {
            BlockState blockStateUp = world.getBlockState(this.scratchPos.set(blockPos.getX(), blockPos.getY() + 1, blockPos.getZ()));

            if (isSameFluid(blockStateUp, fluid)) {
                return 1.0f;
            } else {
                return 1.0f - LiquidBlock.getHeightLoss(blockState.get(LiquidBlock.LEVEL));
            }
        }

        if (!blockState.getBlock().getMaterial().isSolid()) {
            return 0.0f;
        }

        return DISCARD_SAMPLE;
    }

    private float sampleFluidHeight(WorldView world, Material fluid, BlockPos origin, Direction offset) {
        return this.sampleFluidHeight(world, fluid, this.secondScratchPos.set(origin.getX() + offset.getOffsetX(), origin.getY() + offset.getOffsetY(), origin.getZ() + offset.getOffsetZ()));
    }

    private void addHeightSample(float sample) {
        if (sample >= 0.8f) {
            this.scratchHeight += sample * 10.0f;
            this.scratchSamples += 10;
        } else if (sample >= 0.0f) {
            this.scratchHeight += sample;
            this.scratchSamples++;
        }

        // else -> sample == DISCARD_SAMPLE
    }

    /**
     * Calculates the height of a corner exactly like vanilla's {@code LiquidRenderer#getLiquidHeight}: the four blocks
     * sharing the corner are sampled, any of them having the same fluid above results in a full corner, falling and
     * source fluids are weighted ten-fold, and non-solid blocks count as empty samples.
     */
    private float vanillaCornerHeight(WorldView world, BlockPos origin, Material fluid, int cornerX, int cornerZ) {
        int samples = 0;
        float loss = 0.0F;

        for (int j = 0; j < 4; j++) {
            int x = origin.getX() + cornerX - (j & 1);
            int z = origin.getZ() + cornerZ - ((j >> 1) & 1);

            if (isSameFluid(world.getBlockState(this.scratchPos.set(x, origin.getY() + 1, z)), fluid)) {
                return 1.0F;
            }

            BlockState blockState = world.getBlockState(this.scratchPos.set(x, origin.getY(), z));
            Block block = blockState.getBlock();

            if (block.getMaterial() == fluid) {
                int level = blockState.get(LiquidBlock.LEVEL);

                if (level >= 8 || level == 0) {
                    loss += LiquidBlock.getHeightLoss(level) * 10.0F;
                    samples += 10;
                }

                loss += LiquidBlock.getHeightLoss(level);
                samples++;
            } else if (!block.getMaterial().isSolid()) {
                loss++;
                samples++;
            }
        }

        return 1.0F - loss / samples;
    }

    /**
     * Calculates the corner height of a fluid block based on the fluid heights of the surrounding blocks by taking samples.
     *
     * @param world        The block view for this render context
     * @param origin       The position of the fluid block
     * @param fluid        The fluid type of the fluid block
     * @param fluidHeight  The fluid block's own fluid height
     * @param dirA         The first direction of the corner
     * @param dirB         The second direction of the corner
     * @param fluidHeightA The fluid height of the block in direction A
     * @param fluidHeightB The fluid height of the block in direction B
     * @param exposedA     Whether the block in direction A is exposed
     * @param exposedB     Whether the block in direction B is exposed
     * @return The calculated corner height
     */
    private float fluidCornerHeight(WorldView world, BlockPos origin, Material fluid, float fluidHeight, Direction dirA, Direction dirB, float fluidHeightA, float fluidHeightB, boolean exposedA, boolean exposedB) {
        float filteredHeightA = exposedA ? fluidHeightA : DISCARD_SAMPLE;
        float filteredHeightB = exposedB ? fluidHeightB : DISCARD_SAMPLE;

        if (filteredHeightA >= 1.0f || filteredHeightB >= 1.0f) {
            return 1.0f;
        }

        float cornerHeight = this.sampleFluidCornerSmart(world, origin, fluid, dirA, dirB, fluidHeightA, fluidHeightB, exposedA, exposedB, filteredHeightA, filteredHeightB);

        if (cornerHeight >= 1.0f) {
            return 1.0f;
        }

        this.addHeightSample(fluidHeight);

        // gather the samples and reset
        float result = this.scratchHeight / this.scratchSamples;

        this.scratchHeight = 0.0f;
        this.scratchSamples = 0;

        return result;
    }

    // samples using the exposure path between the neighboring blocks. This prevents slants from appearing when there's a fully blocked block next to a fluid. The downside is that it can somewhat obscure which direction the water is actually flowing.
    private float sampleFluidCornerSmart(WorldView world, BlockPos origin, Material fluid, Direction dirA, Direction dirB, float fluidHeightA, float fluidHeightB, boolean exposedA, boolean exposedB, float filteredHeightA, float filteredHeightB) {
        //  "D" stands for diagonal
        boolean exposedADB = false;

        // if there is any fluid on either side, check if the diagonal has any
        if (filteredHeightA > 0.0f || filteredHeightB > 0.0f) {
            // check that there's an accessible path to the diagonal
            this.secondScratchPos.set(origin.getX() + dirA.getOffsetX(), origin.getY(), origin.getZ() + dirA.getOffsetZ());
            boolean exposedAD = this.isSideExposedOffset(world, this.secondScratchPos, dirB, 1.0f);

            this.secondScratchPos.set(origin.getX() + dirB.getOffsetX(), origin.getY(), origin.getZ() + dirB.getOffsetZ());
            boolean exposedBD = this.isSideExposedOffset(world, this.secondScratchPos, dirA, 1.0f);

            exposedADB = exposedAD && exposedBD;
            if (exposedA && exposedAD || exposedB && exposedBD) {
                // add a sample using diagonal block's fluid height
                BlockPos abNeighbor = this.secondScratchPos.set(origin.getX() + dirA.getOffsetX() + dirB.getOffsetX(), origin.getY(), origin.getZ() + dirA.getOffsetZ() + dirB.getOffsetZ());
                float height = this.sampleFluidHeight(world, fluid, abNeighbor);

                if (height >= 1.0f) {
                    return 1.0f;
                }

                this.addHeightSample(height);
            }
        }

        // add samples for the sides if they're exposed or if there's a path through the diagonal to them
        if (exposedA || exposedB && exposedADB) {
            this.addHeightSample(fluidHeightA);
        }
        if (exposedB || exposedA && exposedADB) {
            this.addHeightSample(fluidHeightB);
        }

        return Float.NaN;
    }

    public void render(LevelSlice level, BlockState blockState, BlockPos blockPos, BlockPos offset, TranslucentGeometryCollector collector, ChunkModelBuilder meshBuilder, net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material material, ColorProvider<BlockState> colorProvider, TextureAtlasSprite[] sprites) {
        Block block = blockState.getBlock();
        Material fluid = block.getMaterial();

        block.updateShape(level, blockPos);

        boolean upVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.UP, blockState);
        boolean downVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.DOWN, blockState);

        boolean northVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.NORTH, blockState);
        boolean southVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.SOUTH, blockState);
        boolean westVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.WEST, blockState);
        boolean eastVisible = this.isFullBlockFluidSideVisible(level, blockPos, Direction.EAST, blockState);

        // stop rendering if all faces of the fluid are occluded
        if (!upVisible && !downVisible && !eastVisible && !westVisible && !northVisible && !southVisible) {
            return;
        }

        boolean isWater = fluid == Material.WATER;

        float northWestHeight, southWestHeight, southEastHeight, northEastHeight;

        if (this.improvedFluidShaping) {
            float fluidHeight = this.sampleFluidHeight(level, fluid, blockPos);

            if (fluidHeight >= 1.0f) {
                northWestHeight = 1.0f;
                southWestHeight = 1.0f;
                southEastHeight = 1.0f;
                northEastHeight = 1.0f;
            } else {
                // calculate the exposure of the side faces using a conservative estimate (1.0f) of the fluid height for deciding what neighbor samples to take
                boolean northExposed = this.isSideExposedOffset(level, blockPos, Direction.NORTH, 1.0f);
                boolean southExposed = this.isSideExposedOffset(level, blockPos, Direction.SOUTH, 1.0f);
                boolean westExposed = this.isSideExposedOffset(level, blockPos, Direction.WEST, 1.0f);
                boolean eastExposed = this.isSideExposedOffset(level, blockPos, Direction.EAST, 1.0f);

                float heightNorth = this.sampleFluidHeight(level, fluid, blockPos, Direction.NORTH);
                float heightSouth = this.sampleFluidHeight(level, fluid, blockPos, Direction.SOUTH);
                float heightEast = this.sampleFluidHeight(level, fluid, blockPos, Direction.EAST);
                float heightWest = this.sampleFluidHeight(level, fluid, blockPos, Direction.WEST);

                northWestHeight = this.fluidCornerHeight(level, blockPos, fluid, fluidHeight, Direction.NORTH, Direction.WEST, heightNorth, heightWest, northExposed, westExposed);
                southWestHeight = this.fluidCornerHeight(level, blockPos, fluid, fluidHeight, Direction.SOUTH, Direction.WEST, heightSouth, heightWest, southExposed, westExposed);
                southEastHeight = this.fluidCornerHeight(level, blockPos, fluid, fluidHeight, Direction.SOUTH, Direction.EAST, heightSouth, heightEast, southExposed, eastExposed);
                northEastHeight = this.fluidCornerHeight(level, blockPos, fluid, fluidHeight, Direction.NORTH, Direction.EAST, heightNorth, heightEast, northExposed, eastExposed);

                // use the approximate exposure data to maybe cull faces
                northVisible &= northExposed;
                southVisible &= southExposed;
                westVisible &= westExposed;
                eastVisible &= eastExposed;
            }
        } else {
            northWestHeight = this.vanillaCornerHeight(level, blockPos, fluid, 0, 0);
            southWestHeight = this.vanillaCornerHeight(level, blockPos, fluid, 0, 1);
            southEastHeight = this.vanillaCornerHeight(level, blockPos, fluid, 1, 1);
            northEastHeight = this.vanillaCornerHeight(level, blockPos, fluid, 1, 0);
        }

        float minHeight = Math.min(Math.min(northWestHeight, southWestHeight), Math.min(southEastHeight, northEastHeight));

        float yOffset = !downVisible ? 0.0F : EPSILON;

        final ModelQuadViewMutable quad = this.quad;

        LightPipeline lighter = isWater && level.useAmbientOcclusion() ? this.smoothLighter : this.flatLighter;

        quad.setFlags(0);

        // calculate up fluid face exposure
        if (upVisible) {
            upVisible = this.isSideExposedOffset(level, blockPos, Direction.UP, minHeight);
        }

        // apply heuristic to not render up face it's in a flooded cave
        boolean inwardsUpFaceVisible = true;
        if (upVisible && isSourceOfType(blockState, fluid)) {
            var exposureResult = this.getUpFaceExposureByNeighbors(level, blockPos, fluid);
            if (this.hiddenFluidCulling) {
                upVisible = exposureResult != NO_EXPOSURE;
            }
            inwardsUpFaceVisible = exposureResult == BOTH_EXPOSED;
        }

        if (upVisible) {
            northWestHeight -= EPSILON;
            southWestHeight -= EPSILON;
            southEastHeight -= EPSILON;
            northEastHeight -= EPSILON;

            float flowAngle = (float) LiquidBlock.getFlowAngle(level, blockPos, fluid);

            TextureAtlasSprite sprite;
            float u1, u2, u3, u4;
            float v1, v2, v3, v4;

            if (flowAngle < -999.0F) {
                sprite = sprites[0];
                u1 = sprite.getU(0.0);
                v1 = sprite.getV(0.0);
                u2 = u1;
                v2 = sprite.getV(16.0);
                u3 = sprite.getU(16.0);
                v3 = v2;
                u4 = u3;
                v4 = v1;
            } else {
                sprite = sprites[1];
                float sin = Mth.sin(flowAngle) * 0.25F;
                float cos = Mth.cos(flowAngle) * 0.25F;
                u1 = sprite.getU(8.0F + (-cos - sin) * 16.0F);
                v1 = sprite.getV(8.0F + (-cos + sin) * 16.0F);
                u2 = sprite.getU(8.0F + (-cos + sin) * 16.0F);
                v2 = sprite.getV(8.0F + (cos + sin) * 16.0F);
                u3 = sprite.getU(8.0F + (cos + sin) * 16.0F);
                v3 = sprite.getV(8.0F + (cos - sin) * 16.0F);
                u4 = sprite.getU(8.0F + (cos - sin) * 16.0F);
                v4 = sprite.getV(8.0F + (-cos - sin) * 16.0F);
            }

            quad.setSprite(sprite);

            // top surface alignedness is calculated with a more relaxed epsilon
            boolean aligned = isAlignedEquals(northEastHeight, northWestHeight)
                    && isAlignedEquals(northWestHeight, southEastHeight)
                    && isAlignedEquals(southEastHeight, southWestHeight)
                    && isAlignedEquals(southWestHeight, northEastHeight);

            // calculate in which direction the crease is best placed and rotate the quad accordingly
            boolean creaseNorthEastSouthWest = aligned
                    || northEastHeight > northWestHeight && northEastHeight > southEastHeight
                    || northEastHeight < northWestHeight && northEastHeight < southEastHeight
                    || southWestHeight > northWestHeight && southWestHeight > southEastHeight
                    || southWestHeight < northWestHeight && southWestHeight < southEastHeight;

            if (creaseNorthEastSouthWest) {
                setVertex(quad, 1, 0.0f, northWestHeight, 0.0f, u1, v1);
                setVertex(quad, 2, 0.0f, southWestHeight, 1.0F, u2, v2);
                setVertex(quad, 3, 1.0F, southEastHeight, 1.0F, u3, v3);
                setVertex(quad, 0, 1.0F, northEastHeight, 0.0f, u4, v4);
            } else {
                setVertex(quad, 0, 0.0f, northWestHeight, 0.0f, u1, v1);
                setVertex(quad, 1, 0.0f, southWestHeight, 1.0F, u2, v2);
                setVertex(quad, 2, 1.0F, southEastHeight, 1.0F, u3, v3);
                setVertex(quad, 3, 1.0F, northEastHeight, 0.0f, u4, v4);
            }

            this.updateQuad(quad, level, blockPos, lighter, Direction.UP, ModelQuadFacing.POS_Y, 1.0F, colorProvider, blockState);
            this.writeQuad(meshBuilder, collector, material, offset, quad, aligned ? ModelQuadFacing.POS_Y : ModelQuadFacing.UNASSIGNED, false);

            if (inwardsUpFaceVisible) {
                this.writeQuad(meshBuilder, collector, material, offset, quad, aligned ? ModelQuadFacing.NEG_Y : ModelQuadFacing.UNASSIGNED, true);
            }
        }

        if (downVisible) {
            TextureAtlasSprite sprite = sprites[0];

            float minU = sprite.getUMin();
            float maxU = sprite.getUMax();
            float minV = sprite.getVMin();
            float maxV = sprite.getVMax();
            quad.setSprite(sprite);

            setVertex(quad, 0, 0.0f, yOffset, 1.0F, minU, maxV);
            setVertex(quad, 1, 0.0f, yOffset, 0.0f, minU, minV);
            setVertex(quad, 2, 1.0F, yOffset, 0.0f, maxU, minV);
            setVertex(quad, 3, 1.0F, yOffset, 1.0F, maxU, maxV);

            this.updateQuad(quad, level, blockPos, lighter, Direction.DOWN, ModelQuadFacing.NEG_Y, 0.5F, colorProvider, blockState);
            this.writeQuad(meshBuilder, collector, material, offset, quad, ModelQuadFacing.NEG_Y, false);
        }

        quad.setFlags(ModelQuadFlags.IS_PARALLEL | ModelQuadFlags.IS_ALIGNED);

        for (Direction dir : DirectionUtil.HORIZONTAL_DIRECTIONS) {
            float c1;
            float c2;
            float x1;
            float z1;
            float x2;
            float z2;

            switch (dir) {
                case NORTH -> {
                    if (!northVisible) {
                        continue;
                    }
                    c1 = northWestHeight;
                    c2 = northEastHeight;
                    x1 = 0.0f;
                    x2 = 1.0F;
                    z1 = EPSILON;
                    z2 = z1;
                }
                case SOUTH -> {
                    if (!southVisible) {
                        continue;
                    }
                    c1 = southEastHeight;
                    c2 = southWestHeight;
                    x1 = 1.0F;
                    x2 = 0.0f;
                    z1 = 1.0f - EPSILON;
                    z2 = z1;
                }
                case WEST -> {
                    if (!westVisible) {
                        continue;
                    }
                    c1 = southWestHeight;
                    c2 = northWestHeight;
                    x1 = EPSILON;
                    x2 = x1;
                    z1 = 1.0F;
                    z2 = 0.0f;
                }
                case EAST -> {
                    if (!eastVisible) {
                        continue;
                    }
                    c1 = northEastHeight;
                    c2 = southEastHeight;
                    x1 = 1.0f - EPSILON;
                    x2 = x1;
                    z1 = 0.0f;
                    z2 = 1.0F;
                }
                default -> {
                    continue;
                }
            }

            var sideFluidHeight = Math.max(c1, c2);
            this.scratchPos.set(blockPos.getX() + dir.getOffsetX(), blockPos.getY(), blockPos.getZ() + dir.getOffsetZ());

            if (this.isFluidSideExposed(level, this.scratchPos, dir, sideFluidHeight)) {
                TextureAtlasSprite sprite = sprites[1];

                boolean isOverlay = false;

                if (sprites.length > 2 && sprites[2] != null) {
                    BlockState adjBlock = level.getBlockState(this.scratchPos);

                    if (PlatformBlockAccess.getInstance().shouldShowFluidOverlay(adjBlock, level, this.scratchPos, blockState)) {
                        sprite = sprites[2];
                        isOverlay = true;
                    }
                }

                float u1 = sprite.getU(8.0);
                float u2 = sprite.getU(0.0);
                float v1 = sprite.getV((1.0F - c1) * 16.0F * 0.5F);
                float v2 = sprite.getV((1.0F - c2) * 16.0F * 0.5F);
                float v3 = sprite.getV(8.0);

                quad.setSprite(sprite);

                setVertex(quad, 0, x2, c2, z2, u2, v2);
                setVertex(quad, 1, x2, yOffset, z2, u2, v3);
                setVertex(quad, 2, x1, yOffset, z1, u1, v3);
                setVertex(quad, 3, x1, c1, z1, u1, v1);

                float br = dir.getAxis() == Direction.Axis.Z ? 0.8F : 0.6F;

                ModelQuadFacing facing = ModelQuadFacing.fromDirection(dir);

                this.updateQuad(quad, level, blockPos, lighter, dir, facing, br, colorProvider, blockState);
                this.writeQuad(meshBuilder, collector, material, offset, quad, facing, false);

                if (!isOverlay) {
                    this.writeQuad(meshBuilder, collector, material, offset, quad, facing.getOpposite(), true);
                }
            }
        }
    }

    private static final int NO_EXPOSURE = 0b00;
    private static final int OUTWARDS_EXPOSED = NO_EXPOSURE | 0b01;
    private static final int BOTH_EXPOSED = OUTWARDS_EXPOSED | 0b10;

    /**
     * This flooded cave heuristic performs a depth-first search looking for a block that causes a fluid quad to be visible and is reachable through a path of same-type fluid source blocks. If such a block exists, the fluid is considered exposed. If it can't be reached, the fluid is considered occluded.
     * <p>
     * Since in some cases only the outward fluid face should be rendered, it returns a bitmask indicating if the inwards and outwards faces are exposed.
     * <p>
     * NOTE: Sometimes this suffers from missing block updates because neighboring chunks aren't rebuild if the block receiving the update wasn't on the chunk border.
     */
    private int getUpFaceExposureByNeighbors(WorldView level, BlockPos origin, Material fluidState) {
        // when hidden fluid culling is enabled, the radius is greater to somewhat compensate for the potential fluid surface interruption
        final int radius = this.hiddenFluidCulling ? 2 : 1;

        // performs a simple DFS using a stack and a visited bit mask
        this.visited = 0;
        this.stack.clear();

        var result = 0;
        result |= this.visitExposureNeighbor(level, origin, fluidState, 0, 0);
        if (result == BOTH_EXPOSED) {
            return result;
        }

        while (!this.stack.isEmpty()) {
            // remove coordinates from the stack in reverse order to preserve their format
            int z = this.stack.removeInt(this.stack.size() - 1);
            int x = this.stack.removeInt(this.stack.size() - 1);

            // traverse into unvisited neighbors, return immediately if both faces are exposed (no further change possible)
            if (x < radius) {
                result |= this.visitExposureNeighbor(level, origin, fluidState, x + 1, z);
                if (result == BOTH_EXPOSED) {
                    return result;
                }
            }
            if (x > -radius) {
                result |= this.visitExposureNeighbor(level, origin, fluidState, x - 1, z);
                if (result == BOTH_EXPOSED) {
                    return result;
                }
            }
            if (z < radius) {
                result |= this.visitExposureNeighbor(level, origin, fluidState, x, z + 1);
                if (result == BOTH_EXPOSED) {
                    return result;
                }
            }
            if (z > -radius) {
                result |= this.visitExposureNeighbor(level, origin, fluidState, x, z - 1);
                if (result == BOTH_EXPOSED) {
                    return result;
                }
            }
        }

        return result;
    }

    private long offsetToMask(int x, int z) {
        return 1L << ((x + 2) + (z + 2) * 5);
    }

    private int visitExposureNeighbor(WorldView level, BlockPos origin, Material fluidState, int xOffset, int zOffset) {
        // stop if position was already visited previously
        var upNeighborMask = this.offsetToMask(xOffset, zOffset);
        if ((this.visited & upNeighborMask) != 0) {
            return NO_EXPOSURE;
        }
        this.visited |= upNeighborMask;

        // stop at solid blocks, don't propagate but also not considered exposed
        var neighborBlockState = level.getBlockState(this.scratchPos.set(origin.getX() + xOffset, origin.getY(), origin.getZ() + zOffset));
        if (neighborBlockState.getBlock().isSolidRender()) {
            return NO_EXPOSURE;
        }

        var fluid = fluidState;
        var aboveBlockState = level.getBlockState(this.scratchPos.set(origin.getX() + xOffset, origin.getY() + 1, origin.getZ() + zOffset));
        var aboveIsSameFluid = isSourceOfType(aboveBlockState, fluid);

        var result = NO_EXPOSURE;

        // propagate connectedness through same-type fluid blocks.
        // only propagate if the block above is not the same fluid. Since if it is, the propagation stops
        // since the potential fluid surface is not connected.
        if (isSourceOfType(neighborBlockState, fluid)) {
            if (!aboveIsSameFluid) {
                this.stack.add(xOffset);
                this.stack.add(zOffset);
            }
        } else {
            result = OUTWARDS_EXPOSED;
        }

        // expose faces if the block above is not the same fluid and not solid, i.e. the up face is visible.
        // If it's a block that should have fluid faces rendered against it, expose both. Otherwise, just the outwards face is rendered
        // to prevent the inwards face from being visible from within the water. However, the outwards face is still visible from the outside
        // and needs to be rendered in any case the block is not solid.
        if (!aboveIsSameFluid && !aboveBlockState.getBlock().isSolidRender()) {
            if (!PlatformBlockAccess.getInstance().shouldShowFluidOverlay(aboveBlockState, level, this.scratchPos, null)) {
                return BOTH_EXPOSED;
            } else {
                // propagation can't stop immediately since the inwards face might still become exposed through further traversal
                result |= OUTWARDS_EXPOSED;
            }
        }

        return result;
    }

    private static boolean isAlignedEquals(float a, float b) {
        return Math.abs(a - b) <= ALIGNED_EQUALS_EPSILON;
    }

    private void updateQuad(ModelQuadViewMutable quad, LevelSlice level, BlockPos pos, LightPipeline lighter, Direction dir, ModelQuadFacing facing, float brightness,
                            ColorProvider<BlockState> colorProvider, BlockState fluidState) {

        int normal;
        if (facing.isAligned()) {
            normal = facing.getPackedAlignedNormal();
        } else {
            normal = quad.calculateNormal();
        }

        quad.setFaceNormal(normal);

        QuadLightData light = this.quadLightData;

        lighter.calculate(quad, pos, light, null, dir, Direction.UP, false, false);

        if (colorProvider != null) {
            colorProvider.getColors(level, pos, this.scratchPos, fluidState, quad, this.quadColors, level.hasBiomeBlend());
        } else {
            for (int i = 0; i < 4; i++) {
                this.quadColors[i] = 0xFFFFFFFF;
            }
        }

        // multiply the per-vertex color against the combined brightness
        // the combined brightness is the per-vertex brightness multiplied by the block's brightness
        for (int i = 0; i < 4; i++) {
            this.quadColors[i] = ColorARGB.toABGR(this.quadColors[i]);
            this.brightness[i] = light.br[i] * brightness;
        }
    }

    private void writeQuad(ChunkModelBuilder builder, TranslucentGeometryCollector collector, net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material material, BlockPos offset, ModelQuadView quad,
                           ModelQuadFacing facing, boolean flip) {
        var vertices = this.vertices;

        for (int i = 0; i < 4; i++) {
            var out = vertices[flip ? (3 - i + 1) & 0b11 : i];
            out.x = offset.getX() + quad.getX(i);
            out.y = offset.getY() + quad.getY(i);
            out.z = offset.getZ() + quad.getZ(i);

            out.color = this.quadColors[i];
            out.ao = this.brightness[i];
            out.u = quad.getTexU(i);
            out.v = quad.getTexV(i);
            out.light = this.quadLightData.lm[i];
        }

        TextureAtlasSprite sprite = quad.getSprite();

        if (sprite != null) {
            builder.addSprite(sprite);
        }

        if (material.isTranslucent() && collector != null) {
            int normal;

            if (facing.isAligned()) {
                normal = facing.getPackedAlignedNormal();
            } else {
                // This was updated earlier in updateQuad. There is no situation where the normal vector should have changed.
                normal = quad.getFaceNormal();
            }

            if (flip) {
                normal = NormI8.flipPacked(normal);
            }

            // discard the quad if it's invalid (i.e. not visible)
            if (collector.appendQuad(vertices, facing, normal)) {
                return;
            }
        }

        var vertexBuffer = builder.getVertexBuffer(facing);
        vertexBuffer.push(vertices, material);
    }

    private static void setVertex(ModelQuadViewMutable quad, int i, float x, float y, float z, float u, float v) {
        quad.setX(i, x);
        quad.setY(i, y);
        quad.setZ(i, z);
        quad.setTexU(i, u);
        quad.setTexV(i, v);
    }
}
