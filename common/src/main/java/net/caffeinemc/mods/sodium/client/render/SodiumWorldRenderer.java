package net.caffeinemc.mods.sodium.client.render;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.FilterMode;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.UniformBufferManager;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.SortedRenderLists;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTracker;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.SortBehavior;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.trigger.CameraMovement;
import net.caffeinemc.mods.sodium.client.render.oit.OitRenderer;
import net.caffeinemc.mods.sodium.client.render.oit.OitStage;
import net.caffeinemc.mods.sodium.client.render.viewport.Camera;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.services.PlatformRuntimeInformation;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.caffeinemc.mods.sodium.client.util.NativeBuffer;
import net.caffeinemc.mods.sodium.client.util.profiling.Profiler;
import net.caffeinemc.mods.sodium.client.util.profiling.ProfilerFiller;
import net.caffeinemc.mods.sodium.client.world.LevelRendererExtension;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.render.block.BlockLayer;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.function.Consumer;

/**
 * Provides an extension to vanilla's {@link net.minecraft.client.render.world.WorldRenderer}.
 */
public class SodiumWorldRenderer {
    private final Minecraft client;

    private ClientWorld level;
    private int renderDistance;

    private Vector3d lastCameraPos;
    private double lastCameraPitch, lastCameraYaw;
    private FogParameters lastFogParameters = FogParameters.NONE;

    /**
     * This matrix is not the same one used for rendering! It does not correspond to anything specific, other than guaranteeing it'll change with rotation.
     */
    private Matrix4f cullMatrix;

    private boolean useEntityCulling;
    private boolean useTranslucencySorting;

    private RenderSectionManager renderSectionManager;
    private UniformBufferManager uniformBufferManager;

    /**
     * @return The SodiumWorldRenderer based on the current dimension
     */
    public static SodiumWorldRenderer instance() {
        var instance = instanceNullable();

        if (instance == null) {
            throw new IllegalStateException("No renderer attached to active level");
        }

        return instance;
    }

    /**
     * @return The SodiumWorldRenderer based on the current dimension, or null if none is attached
     */
    public static SodiumWorldRenderer instanceNullable() {
        var level = Minecraft.getInstance().worldRenderer;

        if (level instanceof LevelRendererExtension extension) {
            return extension.sodium$getWorldRenderer();
        }

        return null;
    }

    public SodiumWorldRenderer(Minecraft client) {
        this.client = client;
    }

    public void setLevel(ClientWorld level) {
        // Check that the level is actually changing
        if (this.level == level) {
            return;
        }

        // If we have a level is already loaded, unload the renderer
        if (this.level != null) {
            this.unloadLevel();
        }

        // If we're loading a new level, load the renderer
        if (level != null) {
            this.loadLevel(level);
        }
    }

    private void loadLevel(ClientWorld level) {
        this.level = level;

        this.initRenderer();
    }

    private void deleteRendererState() {
        if (this.renderSectionManager != null) {
            this.renderSectionManager.destroy();
            this.renderSectionManager = null;
        }
        if (this.uniformBufferManager != null) {
            this.uniformBufferManager.delete();
            this.uniformBufferManager = null;
        }
    }

    private void unloadLevel() {
        this.deleteRendererState();
        this.level = null;
    }

    /**
     * @return The number of chunk renders which are visible in the current camera's frustum
     */
    public int getVisibleChunkCount() {
        return this.renderSectionManager.getVisibleChunkCount();
    }

    /**
     * Notifies the chunk renderer that the graph scene has changed and should be re-computed.
     */
    public void scheduleTerrainUpdate() {
        // BUG: seems to be called before init
        if (this.renderSectionManager != null) {
            this.renderSectionManager.markGraphDirty();
        }
    }

    /**
     * @return True if no chunks are pending rebuilds
     */
    public boolean isTerrainRenderComplete() {
        return this.renderSectionManager.getBuilder().isBuildQueueEmpty();
    }

    public void updateFogColor(Vector4f fogColor) {
        this.lastFogParameters = new FogParameters(fogColor, this.lastFogParameters);
    }

    /**
     * Called prior to any chunk rendering in order to update necessary state.
     */
    public void setupTerrain(Camera camera,
                             Viewport viewport,
                             FogParameters fogParameters,
                             boolean useOcclusionCulling,
                             boolean updateChunksImmediately,
                             Matrix4f cullMatrix) {
        NativeBuffer.reclaim(false);

        this.useEntityCulling = SodiumClientMod.options().performance.useEntityCulling;
        this.processChunkEvents();

        if (this.client.options.viewDistance != this.renderDistance) {
            this.reload();
        }


        ProfilerFiller profiler = Profiler.get();
        profiler.push("camera_setup");

        LocalClientPlayerEntity player = this.client.player;

        if (player == null) {
            throw new IllegalStateException("Client instance has no active player entity");
        }

        Vec3d posRaw = camera.position();
        Vector3d pos = new Vector3d(posRaw.x, posRaw.y, posRaw.z);
        float pitch = camera.xRot();
        float yaw = camera.yRot();

        if (this.lastCameraPos == null) {
            this.lastCameraPos = pos;
        }
        if (this.cullMatrix == null) {
            this.cullMatrix = new Matrix4f(cullMatrix);
        }
        boolean cameraLocationChanged = !pos.equals(this.lastCameraPos);
        boolean fogDistanceChanged = fogParameters.cullDistance() != this.lastFogParameters.cullDistance();
        boolean cameraAngleChanged = pitch != this.lastCameraPitch || yaw != this.lastCameraYaw;
        boolean cameraProjectionChanged = !cullMatrix.equals(this.cullMatrix, 0.0001f);

        this.cullMatrix.set(cullMatrix);

        this.lastCameraPitch = pitch;
        this.lastCameraYaw = yaw;

        if (cameraLocationChanged || fogDistanceChanged || cameraAngleChanged || cameraProjectionChanged) {
            this.renderSectionManager.notifyChangedCamera();
        }

        this.lastFogParameters = fogParameters;

        this.renderSectionManager.prepareFrame(pos);
        this.uniformBufferManager.prepareFrame();

        if (cameraLocationChanged) {
            profiler.popPush("translucent_triggering");

            this.renderSectionManager.processGFNIMovement(new CameraMovement(this.lastCameraPos, pos));
            this.lastCameraPos = pos;
        }

        int maxChunkUpdates = updateChunksImmediately ? this.renderDistance : 1;

        for (int i = 0; i < maxChunkUpdates; i++) {
            this.renderSectionManager.prepareRender();

            profiler.popPush("chunk_render_lists");

            this.renderSectionManager.prepareRenderTrees(viewport, fogParameters, useOcclusionCulling);

            profiler.popPush("chunk_update");

            this.renderSectionManager.cleanupAndFlip(this.uniformBufferManager);
            this.renderSectionManager.updateChunks(viewport, updateChunksImmediately);

            profiler.popPush("chunk_upload");

            this.renderSectionManager.processChunkBuilds(viewport, this.uniformBufferManager);

            if (!this.renderSectionManager.needsUpdate()) {
                break;
            }
        }

        profiler.popPush("chunk_render_lists");

        this.renderSectionManager.finalizeRenderLists(camera, viewport, fogParameters, updateChunksImmediately);

        profiler.popPush("chunk_render_tick");

        this.renderSectionManager.tickVisibleRenders();

        profiler.pop();
    }

    private void processChunkEvents() {
        this.renderSectionManager.beforeSectionUpdates();
        var tracker = ChunkTrackerHolder.get(this.level);
        tracker.forEachEvent(this.renderSectionManager::onChunkAdded, this.renderSectionManager::onChunkRemoved);
    }

    /**
     * Performs a render pass for the given {@link BlockLayer} and draws all visible chunks for it.
     */
    public void drawChunkLayer(BlockLayer layer, ChunkRenderMatrices matrices, double x, double y, double z) {
        TerrainRenderPass pass = switch (layer) {
            case SOLID -> DefaultTerrainRenderPasses.SOLID;
            case CUTOUT_MIPPED -> DefaultTerrainRenderPasses.CUTOUT;
            case TRANSLUCENT -> DefaultTerrainRenderPasses.TRANSLUCENT;
            default -> null;
        };

        if (pass == null) {
            return;
        }

        GpuSampler terrainSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST, FilterMode.NEAREST, false, this.client.options.mipmapLevels > 0);

        if (pass == DefaultTerrainRenderPasses.TRANSLUCENT && OitRenderer.isEnabled()) {
            OitRenderer.render(this, matrices, x, y, z, this.lastFogParameters, terrainSampler);
            return;
        }

        try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(pass::getName)) {
            this.renderLayer(matrices, pass, x, y, z, this.lastFogParameters, terrainSampler, renderPass, null);
        }
    }

    public void renderLayer(ChunkRenderMatrices matrices, TerrainRenderPass pass, double x, double y, double z, FogParameters fogParameters, GpuSampler terrainSampler, RenderPass renderPass, @Nullable OitStage stage) {
        this.uniformBufferManager.update(matrices, fogParameters);

        this.renderSectionManager.getChunkRenderer().render(matrices, this.renderSectionManager.getRenderLists(), pass,
                new CameraTransform(x, y, z), fogParameters, this.useTranslucencySorting, renderPass,
                terrainSampler, this.uniformBufferManager.getUniformBuffer(), this.uniformBufferManager.getSectionTimeInfo(), stage);
    }

    public void reload() {
        if (this.level == null) {
            return;
        }

        this.initRenderer();
    }

    public void endFrame() {
        if (this.uniformBufferManager != null) {
            this.uniformBufferManager.endFrame();
        }
    }

    private void initRenderer() {
        this.deleteRendererState();

        // translucency sorting can be disabled in development environments by setting the debug option in the config file
        this.useTranslucencySorting = !PlatformRuntimeInformation.getInstance().isDevelopmentEnvironment() || SodiumClientMod.options().debug.terrainSortingEnabled;
        var sortBehavior = this.useTranslucencySorting ? SortBehavior.DYNAMIC_DEFER_NEARBY_ZERO_FRAMES : SortBehavior.OFF;

        this.renderDistance = this.client.options.viewDistance;

        this.renderSectionManager = new RenderSectionManager(this.level, this.renderDistance, sortBehavior);
        this.uniformBufferManager = new UniformBufferManager(this.level, this.renderDistance);

        var tracker = ChunkTrackerHolder.get(this.level);
        ChunkTracker.forEachChunk(tracker.getReadyChunks(), this.renderSectionManager::onChunkAdded);
    }

    public void renderBlockEntities(float tickDelta) {
        this.iterateVisibleBlockEntities(blockEntity -> BlockEntityRenderDispatcher.INSTANCE.render(blockEntity, tickDelta, -1));
    }

    public void iterateVisibleBlockEntities(Consumer<BlockEntity> blockEntityConsumer) {
        SortedRenderLists renderLists = this.renderSectionManager.getRenderLists();
        Iterator<ChunkRenderList> renderListIterator = renderLists.iterator();

        while (renderListIterator.hasNext()) {
            var renderList = renderListIterator.next();

            var renderRegion = renderList.getRegion();
            var renderSectionIterator = renderList.sectionsWithEntitiesIterator();

            if (renderSectionIterator == null) {
                continue;
            }

            while (renderSectionIterator.hasNext()) {
                var renderSectionId = renderSectionIterator.nextByteAsInt();
                var blockEntities = renderRegion.getCulledBlockEntities(renderSectionId);

                if (blockEntities == null) {
                    continue;
                }

                for (BlockEntity blockEntity : blockEntities) {
                    blockEntityConsumer.accept(blockEntity);
                }
            }
        }

        for (var renderSection : this.renderSectionManager.getSectionsWithGlobalEntities()) {
            var blockEntities = renderSection.getRegion().getGlobalBlockEntities(renderSection.getSectionIndex());

            if (blockEntities == null) {
                continue;
            }

            for (BlockEntity blockEntity : blockEntities) {
                blockEntityConsumer.accept(blockEntity);
            }
        }
    }

    // the volume of a section multiplied by the number of sections to be checked at most
    private static final double MAX_ENTITY_CHECK_VOLUME = 16 * 16 * 16 * 50;

    /**
     * Returns whether the entity intersects with any visible chunks in the graph.
     * <p>
     * Note that this method assumes the entity is within the frustum. It does not perform a frustum check.
     *
     * @return True if the entity is visible, otherwise false
     */
    public boolean isEntityVisible(Entity entity) {
        if (!this.useEntityCulling) {
            return true;
        }

        // Ensure entities with outlines or nametags are always visible
        if (entity instanceof PlayerEntity || (entity.hasCustomName() && entity.isCustomNameVisible())) {
            return true;
        }

        Box bb = entity.getShape();

        if (bb.isInvalid() || bb.getAverageSideLength() == 0.0) {
            bb = new Box(entity.x - 2.0, entity.y - 2.0, entity.z - 2.0, entity.x + 2.0, entity.y + 2.0, entity.z + 2.0);
        }

        // bail on very large entities to avoid checking many sections
        double entityVolume = (bb.maxX - bb.minX) * (bb.maxY - bb.minY) * (bb.maxZ - bb.minZ);
        if (entityVolume > MAX_ENTITY_CHECK_VOLUME) {
            // large entities are only frustum tested, their sections are not checked for visibility
            return true;
        }

        return this.isBoxVisible(bb.minX, bb.minY, bb.minZ, bb.maxX, bb.maxY, bb.maxZ);
    }

    public boolean isBoxVisible(double x1, double y1, double z1, double x2, double y2, double z2) {
        // Boxes outside the valid level height will never map to a rendered chunk
        // Always render these boxes, or they'll be culled incorrectly!
        if (y2 < 0 + 0.5D || y1 > 255 - 0.5D) {
            return true;
        }

        return this.renderSectionManager.isBoxVisible(x1, y1, z1, x2, y2, z2);
    }

    @Nullable
    public String getChunksDebugString() {
        if (this.renderSectionManager == null) {
            return null;
        }

        return this.renderSectionManager.getChunksDebugString();
    }

    /**
     * Schedules chunk rebuilds for all chunks in the specified block region.
     */
    public void scheduleRebuildForBlockArea(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean playerChanged) {
        this.scheduleRebuildForChunks(minX >> 4, minY >> 4, minZ >> 4, maxX >> 4, maxY >> 4, maxZ >> 4, playerChanged);
    }

    /**
     * Schedules chunk rebuilds for all chunks in the specified chunk region.
     */
    public void scheduleRebuildForChunks(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean playerChanged) {
        for (int chunkX = minX; chunkX <= maxX; chunkX++) {
            for (int chunkY = minY; chunkY <= maxY; chunkY++) {
                for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
                    this.scheduleRebuildForChunk(chunkX, chunkY, chunkZ, playerChanged);
                }
            }
        }
    }

    /**
     * Schedules a chunk rebuild for the render belonging to the given chunk section position.
     */
    public void scheduleRebuildForChunk(int x, int y, int z, boolean playerChanged) {
        this.renderSectionManager.scheduleRebuild(x, y, z, playerChanged);
    }

    public Collection<String> getDebugStrings(boolean verbose) {
        return this.renderSectionManager == null ? Collections.emptyList() : this.renderSectionManager.getDebugStrings(verbose);
    }

    public Vector3d getCameraPosition() {
        return this.lastCameraPos;
    }

    public FogParameters getFogParameters() {
        return this.lastFogParameters;
    }

    public boolean isSectionReady(int x, int y, int z) {
        return this.renderSectionManager.isSectionBuilt(x, y, z);
    }

    public void renderBufferDebug(GuiGraphicsExtractor guiGraphics) {
        if (this.renderSectionManager != null) {
            this.renderSectionManager.renderBufferDebug(guiGraphics);
        }
    }

    public void prepareChunkRendering(ChunkRenderMatrices matrices, double x, double y, double z) {
        if (this.renderSectionManager != null) {
            this.renderSectionManager.prepareChunkRendering(matrices, x, y, z, this.useTranslucencySorting);
        }
    }
}
