package net.caffeinemc.mods.sodium.mixin.core.render.world;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.caffeinemc.mods.sodium.client.render.viewport.Camera;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.render.viewport.frustum.SimpleFrustum;
import net.caffeinemc.mods.sodium.client.util.FogStorage;
import net.caffeinemc.mods.sodium.client.world.LevelRendererExtension;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.Culler;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.block.BlockLayer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Set;

@Mixin(WorldRenderer.class)
public abstract class MixinWorldRenderer implements LevelRendererExtension {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private ClientWorld world;

    @Shadow
    @Final
    private EntityRenderDispatcher entityRenderDispatcher;

    @Shadow
    @Final
    private Set<BlockEntity> globalBlockEntities;

    @Shadow
    private int lastViewDistance;

    @Shadow
    private int entityRenderCooldown;

    @Shadow
    private int renderedEntityCount;

    @Shadow
    private boolean useVbo;

    @Shadow
    private boolean viewChanged;

    @Shadow
    protected abstract void renderStars();

    @Shadow
    protected abstract void renderLightSky();

    @Shadow
    protected abstract void renderDarkSky();

    @Unique
    private SodiumWorldRenderer renderer;

    @Unique
    private ChunkRenderMatrices matrices = new ChunkRenderMatrices(new Matrix4f(), new Matrix4f());

    @Unique
    private int lastMatrixFrame = -1;

    @Unique
    private int frame;

    @Override
    public SodiumWorldRenderer sodium$getWorldRenderer() {
        return this.renderer;
    }

    @Override
    public void sodium$setMatrices(ChunkRenderMatrices matrices) {
        this.matrices = matrices;
    }

    @Override
    public ChunkRenderMatrices sodium$getMatrices() {
        return this.matrices;
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void init(Minecraft minecraft, CallbackInfo ci) {
        this.renderer = new SodiumWorldRenderer(minecraft);
    }

    @Inject(method = "setWorld", at = @At("RETURN"))
    private void onWorldChanged(ClientWorld world, CallbackInfo ci) {
        if (world == null) {
            this.renderer.setLevel(null);
        }
    }

    @Inject(method = "reload()V", at = @At("HEAD"), cancellable = true)
    private void onReload(CallbackInfo ci) {
        ci.cancel();

        if (this.world == null) {
            return;
        }

        this.viewChanged = true;
        Blocks.LEAVES.setCulling(this.minecraft.options.fancyGraphics);
        Blocks.LEAVES2.setCulling(this.minecraft.options.fancyGraphics);
        this.lastViewDistance = this.minecraft.options.viewDistance;

        boolean usedVbo = this.useVbo;
        this.useVbo = GLX.useVbo();

        if (usedVbo != this.useVbo) {
            this.renderStars();
            this.renderLightSky();
            this.renderDarkSky();
        }

        synchronized (this.globalBlockEntities) {
            this.globalBlockEntities.clear();
        }

        this.renderer.setLevel(this.world);
        this.renderer.reload();

        this.entityRenderCooldown = 2;
    }

    @Inject(method = "setupRender", at = @At("HEAD"), cancellable = true)
    private void onSetupRender(Entity entity, double tickDelta, Culler culler, int frame, boolean spectator, CallbackInfo ci) {
        ci.cancel();

        this.frame++;

        Camera camera = Camera.of(entity, (float) tickDelta);
        Frustum frustum = Frustum.INSTANCE;

        Matrix4f cullMatrix = new Matrix4f().set(frustum.projectionMatrix)
                .mul(new Matrix4f().set(frustum.modelMatrix));

        Matrix4f eyeFrustum = new Matrix4f(cullMatrix)
                .translate((float) (camera.position().x - camera.renderOrigin().x),
                        (float) (camera.position().y - camera.renderOrigin().y),
                        (float) (camera.position().z - camera.renderOrigin().z));

        Viewport viewport = new Viewport(new SimpleFrustum(new FrustumIntersection(eyeFrustum, false)), new Vector3d(camera.position().x, camera.position().y, camera.position().z));

        boolean useOcclusionCulling = this.minecraft.smartCull &&
                !(spectator && this.world.getBlockState(new BlockPos(camera.position().x, camera.position().y, camera.position().z)).getBlock().isOpaque());

        this.renderer.setupTerrain(camera, viewport, ((FogStorage) this.minecraft.gameRenderer).sodium$getFogParameters(), useOcclusionCulling, false, cullMatrix);
    }

    @Inject(method = "compileChunksUntil", at = @At("HEAD"), cancellable = true)
    private void onCompileChunks(long time, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "render(Lnet/minecraft/client/render/block/BlockLayer;DILnet/minecraft/entity/Entity;)I", at = @At("HEAD"), cancellable = true)
    private void onRenderLayer(BlockLayer layer, double tickDelta, int anaglyphRenderPass, Entity entity, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(0);

        if (layer == BlockLayer.CUTOUT) {
            return;
        }

        double x = entity.prevX + (entity.x - entity.prevX) * tickDelta;
        double y = entity.prevY + (entity.y - entity.prevY) * tickDelta;
        double z = entity.prevZ + (entity.z - entity.prevZ) * tickDelta;

        if (this.lastMatrixFrame != this.frame) {
            this.lastMatrixFrame = this.frame;
            this.matrices = captureMatrices();
            this.renderer.prepareChunkRendering(this.matrices, x, y, z);
        }

        this.renderer.drawChunkLayer(layer, this.matrices, x, y, z);
    }

    @Unique
    private static ChunkRenderMatrices captureMatrices() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buffer = stack.mallocFloat(16);

            GL11C.glGetFloatv(GL11.GL_PROJECTION_MATRIX, buffer);
            Matrix4f projection = new Matrix4f(buffer);

            GL11C.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, buffer);
            Matrix4f modelView = new Matrix4f(buffer);

            return new ChunkRenderMatrices(projection, modelView);
        }
    }

    @Inject(method = "renderEntities", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = "ldc=entities", shift = At.Shift.AFTER))
    private void onRenderEntities(Entity camera, Culler culler, float tickDelta, CallbackInfo ci) {
        double cameraX = camera.lastX + (camera.x - camera.lastX) * tickDelta;
        double cameraY = camera.lastY + (camera.y - camera.lastY) * tickDelta;
        double cameraZ = camera.lastZ + (camera.z - camera.lastZ) * tickDelta;

        Entity view = this.minecraft.getCamera();
        boolean sleeping = view instanceof LivingEntity && ((LivingEntity) view).isSleeping();

        int viewDistance = this.minecraft.options.viewDistance;
        int cameraChunkX = MathHelper.floor(view.x) >> 4;
        int cameraChunkZ = MathHelper.floor(view.z) >> 4;

        List<Entity> entities = this.world.getEntities();

        for (int i = 0; i < entities.size(); i++) {
            Entity entity = entities.get(i);

            if (Math.abs((MathHelper.floor(entity.x) >> 4) - cameraChunkX) > viewDistance ||
                    Math.abs((MathHelper.floor(entity.z) >> 4) - cameraChunkZ) > viewDistance) {
                continue;
            }

            boolean shouldRender = this.entityRenderDispatcher.shouldRender(entity, culler, cameraX, cameraY, cameraZ) || entity.rider == this.minecraft.player;

            if (shouldRender) {
                if (entity == view && this.minecraft.options.perspective == 0 && !sleeping ||
                        entity.y >= 0.0 && entity.y < 256.0 && !this.world.isChunkLoaded(new BlockPos(entity))) {
                    continue;
                }

                this.renderedEntityCount++;
                this.entityRenderDispatcher.render(entity, tickDelta);
            }

            if (!shouldRender && entity instanceof WitherSkullEntity) {
                this.minecraft.getEntityRenderDispatcher().renderNameTag(entity, tickDelta);
            }
        }
    }

    @Inject(method = "renderEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/Lighting;turnOn()V", ordinal = 1, shift = At.Shift.AFTER))
    private void onRenderBlockEntities(Entity camera, Culler culler, float tickDelta, CallbackInfo ci) {
        this.renderer.renderBlockEntities(tickDelta);
    }

    @Inject(method = "notifyBlockChanged", at = @At("HEAD"), cancellable = true)
    private void onBlockChanged(BlockPos pos, CallbackInfo ci) {
        ci.cancel();

        this.renderer.scheduleRebuildForBlockArea(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, true);
    }

    @Inject(method = "notifyLightChanged", at = @At("HEAD"), cancellable = true)
    private void onLightChanged(BlockPos pos, CallbackInfo ci) {
        ci.cancel();

        this.renderer.scheduleRebuildForBlockArea(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1, false);
    }

    @Inject(method = "notifyRegionChanged", at = @At("HEAD"), cancellable = true)
    private void onRegionChanged(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, CallbackInfo ci) {
        ci.cancel();

        this.renderer.scheduleRebuildForBlockArea(minX - 1, minY - 1, minZ - 1, maxX + 1, maxY + 1, maxZ + 1, false);
    }

    @Inject(method = "onViewChanged", at = @At("RETURN"))
    private void onViewChanged(CallbackInfo ci) {
        this.renderer.scheduleTerrainUpdate();
    }

    @Inject(method = "getChunkDebugInfo", at = @At("HEAD"), cancellable = true)
    private void onGetChunkDebugInfo(CallbackInfoReturnable<String> cir) {
        String debug = this.renderer.getChunksDebugString();
        cir.setReturnValue(debug != null ? debug : "");
    }
}
