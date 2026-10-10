package net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ExtendedBlockEntityType;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.estimation.MeshTaskSizeEstimator;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderCache;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionInfo;
import net.caffeinemc.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.DirectionalVisGraph;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortBehavior;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortType;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.TranslucentGeometryCollector;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.data.DynamicData;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.data.DynamicSorter;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.data.PresentTranslucentData;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.data.TranslucentData;
import net.caffeinemc.mods.sodium.client.services.PlatformLevelRenderHooks;
import net.caffeinemc.mods.sodium.client.util.task.CancellationToken;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.caffeinemc.mods.sodium.client.world.cloned.ChunkRenderContext;
import net.caffeinemc.mods.sodium.client.util.profiling.Profiler;
import net.caffeinemc.mods.sodium.client.util.profiling.ProfilerFiller;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.WeightedBakedModel;
import net.minecraft.client.Minecraft;
import net.minecraft.util.crash.CrashException;
import net.minecraft.util.crash.CrashReport;
import net.minecraft.util.crash.CrashReportCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.WorldGeneratorType;
import org.joml.Vector3dc;

import java.util.Map;

/**
 * Rebuilds all the meshes of a chunk for each given render pass with non-occluded blocks. The result is then uploaded
 * to graphics memory on the main thread.
 * <p>
 * This task takes a slice of the level from the thread it is created on. Since these slices require rather large
 * array allocations, they are pooled to ensure that the garbage collector doesn't become overloaded.
 */
public class ChunkBuilderMeshingTask extends ChunkBuilderTask<ChunkBuildOutput> {
    private final ChunkRenderContext renderContext;
    private final SortBehavior sortBehavior;
    private final boolean forceSort;
    private final boolean blockingTask;
    private final long chunkCaptureTime;

    public ChunkBuilderMeshingTask(RenderSection render, int buildTime, Vector3dc absoluteCameraPos, ChunkRenderContext renderContext, SortBehavior sortBehavior, boolean forceSort, boolean blockingTask, long chunkCaptureTime) {
        super(render, buildTime, absoluteCameraPos);
        this.renderContext = renderContext;
        this.sortBehavior = sortBehavior;
        this.forceSort = forceSort;
        this.blockingTask = blockingTask;
        this.chunkCaptureTime = chunkCaptureTime;
    }

    @Override
    public ChunkBuildOutput execute(ChunkBuildContext buildContext, CancellationToken cancellationToken) {
        ProfilerFiller profiler = Profiler.get();
        BuiltSectionInfo.Builder renderData = new BuiltSectionInfo.Builder();
        DirectionalVisGraph occluder = new DirectionalVisGraph();

        ChunkBuildBuffers buffers = buildContext.buffers;
        buffers.init(renderData, this.section.getSectionIndex());

        BlockRenderCache cache = buildContext.cache;
        cache.init(this.renderContext);

        LevelSlice slice = cache.getWorldSlice();

        int minX = this.section.getOriginX();
        int minY = this.section.getOriginY();
        int minZ = this.section.getOriginZ();

        int maxX = minX + 16;
        int maxY = minY + 16;
        int maxZ = minZ + 16;

        // Initialise with minX/minY/minZ so initial getBlockState crash context is correct
        BlockPos.Mutable blockPos = new BlockPos.Mutable(minX, minY, minZ);
        BlockPos.Mutable modelOffset = new BlockPos.Mutable();

        boolean sortEnabled = this.sortBehavior != SortBehavior.OFF;
        TranslucentGeometryCollector collector;
        if (sortEnabled) {
            collector = new TranslucentGeometryCollector(this.section.getPosition(), this.sortBehavior);
        } else {
            collector = null;
        }
        BlockRenderer blockRenderer = cache.getBlockRenderer();
        blockRenderer.prepare(buffers, slice, collector);

        boolean debugWorld = slice.getGeneratorType() == WorldGeneratorType.DEBUG_ALL_BLOCK_STATES;
        boolean allowAlternatives = Minecraft.getInstance().options.allowBlockAlternatives;

        profiler.push("render blocks");
        try {
            for (int y = minY; y < maxY; y++) {
                if (cancellationToken.isCancelled()) {
                    return null;
                }

                for (int z = minZ; z < maxZ; z++) {
                    for (int x = minX; x < maxX; x++) {
                        BlockState blockState = slice.getBlockState(x, y, z);
                        Block block = blockState.getBlock();

                        if (block.getMaterial() == Material.AIR) {
                            continue;
                        }

                        blockPos.set(x, y, z);
                        int localX = x & 15;
                        int localY = y & 15;
                        int localZ = z & 15;
                        modelOffset.set(localX, localY, localZ);

                        int renderType = block.getRenderType();

                        if (renderType == 3) {
                            BlockState renderState = blockState;

                            if (!debugWorld) {
                                try {
                                    renderState = block.resolveVirtualProperties(blockState, slice, blockPos);
                                } catch (Exception ignored) {
                                }
                            }

                            BakedModel model = cache.getBlockModels()
                                    .getModel(renderState);

                            if (allowAlternatives && model instanceof WeightedBakedModel weighted) {
                                model = weighted.pick(MathHelper.hashCode(x, y, z));
                            }

                            blockRenderer.renderModel(model, renderState, blockPos, modelOffset);
                        } else if (renderType == 1) {
                            cache.getFluidRenderer().render(slice, blockState, blockState, blockPos, modelOffset, collector, buffers);
                        }

                        if (block.hasBlockEntity()) {
                            BlockEntity entity = slice.getBlockEntity(blockPos);

                            if (entity != null && ExtendedBlockEntityType.shouldRender(entity, slice, blockPos)
                                    && !cache.getChestBaker().tryBake(slice, blockState, entity, blockPos, modelOffset, buffers)) {
                                BlockEntityRenderer<BlockEntity> renderer = BlockEntityRenderDispatcher.INSTANCE.getRenderer(entity);

                                if (renderer != null) {
                                    renderData.addBlockEntity(entity, !renderer.shouldRenderOffScreen());
                                }
                            }
                        }

                        if (block.isSolidRender()) {
                            occluder.setOpaque(localX, localY, localZ);
                        }
                    }
                }
            }
        } catch (CrashException ex) {
            // Propagate existing crashes (add context)
            throw this.fillCrashInfo(ex.getReport(), slice, blockPos);
        } catch (Exception ex) {
            // Create a new crash report for other exceptions (e.g. thrown in getQuads)
            throw this.fillCrashInfo(CrashReport.of(ex, "Encountered exception while building chunk meshes"), slice, blockPos);
        }
        profiler.popPush("mesh appenders");

        var origin = this.renderContext.getOrigin();
        PlatformLevelRenderHooks.INSTANCE.runChunkMeshAppenders(this.renderContext.getRenderers(), type -> buffers.get(DefaultMaterials.forChunkLayer(type)).asFallbackVertexConsumer(DefaultMaterials.forChunkLayer(type), collector, origin.minBlockX(), origin.minBlockY(), origin.minBlockZ()),
                slice, origin.origin());

        for (TerrainRenderPass pass : DefaultTerrainRenderPasses.ALL) {
            buffers.get(pass).flushFallbackVertexConsumer();
        }

        blockRenderer.release();

        SortType sortType = SortType.NONE;
        if (sortEnabled) {
            sortType = collector.finishRendering();
        }

        // cancellation opportunity right before translucent sorting
        if (cancellationToken.isCancelled()) {
            profiler.pop();
            return null;
        }
        profiler.popPush("translucency sorting");

        boolean reuseUploadedData = false;
        boolean reuseTSData = false;
        TranslucentData translucentData = null;
        DynamicSorter reusedSorter = null;
        if (sortEnabled) {
            TranslucentData oldData = this.section.getTranslucentData();

            if (oldData instanceof DynamicData dynamicData) {
                // if the geometry planes have already been cleared from the dynamic sorter,
                // we cannot reuse this TS data as it cannot be re-integrated into the triggering system
                reusedSorter = dynamicData.getSorter(false);
                if (reusedSorter.getGeometryPlanes() == null) {
                    reusedSorter = null;
                    oldData = null;
                }
            } else if (this.forceSort) {
                // Reusing non-dynamic data leads to attempting to sort with it again,
                // which throws an exception since it can only generate a sorter once.
                // To prevent this, reusing data is prevented when forceSort is enabled and the data is not dynamic.
                oldData = null;
            }

            try {
                translucentData = collector.getTranslucentData(oldData, this);
            } catch (Exception ex) {
                // Create a new crash report for exceptions thrown during sort preparation
                throw this.fillCrashInfo(CrashReport.of(ex, "Encountered exception while preparing for translucency sorting"), slice, null);
            }
            reuseTSData = translucentData == oldData;
            reuseUploadedData = !this.forceSort && reuseTSData;
        }

        profiler.popPush("meshing");

        Map<TerrainRenderPass, BuiltSectionMeshParts> meshes = new Reference2ReferenceOpenHashMap<>();
        var visibleSlices = DefaultChunkRenderer.getVisibleFaces(
                (int) this.absoluteCameraPos.x(), (int) this.absoluteCameraPos.y(), (int) this.absoluteCameraPos.z(),
                this.section.getChunkX(), this.section.getChunkY(), this.section.getChunkZ());

        if (translucentData != null && translucentData.meshesWereModified()) {
            meshes.put(DefaultTerrainRenderPasses.TRANSLUCENT, buffers.createModifiedTranslucentMesh(translucentData.getUpdatedQuads()));
            renderData.addRenderPass(DefaultTerrainRenderPasses.TRANSLUCENT);
        }

        for (TerrainRenderPass pass : DefaultTerrainRenderPasses.ALL) {
            if (meshes.containsKey(pass)) {
                continue;
            }

            // if the translucent geometry needs to share an index buffer between the directions,
            // consolidate all translucent geometry into UNASSIGNED
            boolean translucentBehavior = sortEnabled && pass.isTranslucent();
            boolean forceUnassigned = translucentBehavior && sortType.needsDirectionMixing;
            boolean sliceReordering = !translucentBehavior || sortType.allowSliceReordering;
            BuiltSectionMeshParts mesh = buffers.createMesh(pass, visibleSlices, forceUnassigned, sliceReordering);

            if (mesh != null) {
                meshes.put(pass, mesh);
                renderData.addRenderPass(pass);
            }
        }

        renderData.setOcclusionData(occluder.resolve());
        var output = new ChunkBuildOutput(this.section, this.submitTime, translucentData, renderData.build(), meshes, this.blockingTask, this.chunkCaptureTime);

        if (sortEnabled) {
            // we need to set the reused sorter on reused dynamic data regardless of whether the uploaded index data is being reused
            if (reuseTSData) {
                // set a sorter so that it retains a copy of the geometry planes for potential re-integration into the triggering system
                // assumption: reusedSorter is only set when we're using dynamic data
                output.setSorter(reusedSorter);
            }

            if (reuseUploadedData) {
                // TODO: problem: when reusing index data, we may be doing so based on uploaded indexes that are not corresponding to the translucent data that ends up getting set on the section.
                output.setContainsNewIndexData(false);
            } else if (translucentData instanceof PresentTranslucentData present) {
                try {
                    var sorter = present.getSorter(true);
                    sorter.writeIndexBuffer(this);
                    output.setSorter(sorter);
                    output.setContainsNewIndexData(true);
                } catch (Exception ex) {
                    // Create a new crash report for exceptions thrown during sorting
                    throw this.fillCrashInfo(CrashReport.of(ex, "Encountered exception while writing index buffer for translucent geometry"), slice, null);
                }
            }
        }

        profiler.pop();

        return output;
    }

    private CrashException fillCrashInfo(CrashReport report, LevelSlice slice, BlockPos pos) {
        CrashReportCategory crashReportSection = report.addCategory("Block being rendered", 1);

        if (pos != null) {
            BlockState state = null;
            try {
                state = slice.getBlockState(pos);
            } catch (Exception ignored) {
            }

            if (state != null) {
                CrashReportCategory.addBlockDetails(crashReportSection, pos, state);
            }
        }

        crashReportSection.add("Chunk section", this.section);
        if (this.renderContext != null) {
            crashReportSection.add("Render context volume", this.renderContext.getVolume());
        }

        return new CrashException(report);
    }

    @Override
    public long estimateTaskSizeWith(MeshTaskSizeEstimator estimator) {
        return estimator.estimateSize(this.section);
    }
}
