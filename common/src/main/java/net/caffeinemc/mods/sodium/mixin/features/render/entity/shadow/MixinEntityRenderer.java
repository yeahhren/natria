package net.caffeinemc.mods.sodium.mixin.features.render.entity.shadow;

import net.caffeinemc.mods.sodium.client.render.immediate.ShadowRenderer;
import net.minecraft.block.Block;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.mob.MobEntity;
import net.minecraft.resource.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
    @Shadow
    @Final
    private static Identifier SHADOW_LOCATION;

    @Shadow
    @Final
    protected EntityRenderDispatcher dispatcher;

    @Shadow
    protected float shadowSize;

    @Unique
    private final BlockPos.Mutable sodium$pos = new BlockPos.Mutable();

    @Unique
    private final BlockPos.Mutable sodium$below = new BlockPos.Mutable();

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private void renderShadowFast(Entity entity, double dx, double dy, double dz, float opacity, float tickDelta, CallbackInfo ci) {
        ci.cancel();

        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        this.dispatcher.textureManager.bind(SHADOW_LOCATION);
        World world = this.dispatcher.world;
        GlStateManager.depthMask(false);

        float radius = this.shadowSize;

        if (entity instanceof MobEntity mob) {
            radius *= mob.getShadowScale();

            if (mob.isBaby()) {
                radius *= 0.5F;
            }
        }

        double x = entity.prevX + (entity.x - entity.prevX) * tickDelta;
        double y = entity.prevY + (entity.y - entity.prevY) * tickDelta;
        double z = entity.prevZ + (entity.z - entity.prevZ) * tickDelta;
        int minX = MathHelper.floor(x - radius);
        int maxX = MathHelper.floor(x + radius);
        int minY = MathHelper.floor(y - radius);
        int maxY = MathHelper.floor(y);
        int minZ = MathHelper.floor(z - radius);
        int maxZ = MathHelper.floor(z + radius);
        double offsetX = dx - x;
        double offsetY = dy - y;
        double offsetZ = dz - z;

        ShadowRenderer.begin();

        BlockPos.Mutable pos = this.sodium$pos;
        BlockPos.Mutable below = this.sodium$below;

        for (int blockZ = minZ; blockZ <= maxZ; blockZ++) {
            for (int blockY = minY; blockY <= maxY; blockY++) {
                double layer = (opacity - (dy - (blockY + offsetY)) / 2.0) * 0.5;

                if (layer <= 0.0) {
                    continue;
                }

                for (int blockX = minX; blockX <= maxX; blockX++) {
                    Block block = world.getBlockState(below.set(blockX, blockY - 1, blockZ)).getBlock();

                    if (!block.isCube() || block.getRenderType() == -1) {
                        continue;
                    }

                    pos.set(blockX, blockY, blockZ);

                    if (world.getRawBrightness(pos) <= 3) {
                        continue;
                    }

                    double alpha = layer * world.getBrightness(pos);

                    if (alpha <= 0.0) {
                        continue;
                    }

                    if (alpha > 1.0) {
                        alpha = 1.0;
                    }

                    double x0 = blockX + block.getMinX() + offsetX;
                    double x1 = blockX + block.getMaxX() + offsetX;
                    double y0 = blockY + block.getMinY() + offsetY + 0.015625;
                    double z0 = blockZ + block.getMinZ() + offsetZ;
                    double z1 = blockZ + block.getMaxZ() + offsetZ;
                    float u0 = (float) ((dx - x0) / 2.0 / radius + 0.5);
                    float u1 = (float) ((dx - x1) / 2.0 / radius + 0.5);
                    float v0 = (float) ((dz - z0) / 2.0 / radius + 0.5);
                    float v1 = (float) ((dz - z1) / 2.0 / radius + 0.5);
                    float a = (float) alpha;

                    ShadowRenderer.quad(x0, x1, y0, z0, z1, u0, u1, v0, v1, a);
                }
            }
        }

        if (!ShadowRenderer.submit()) {
            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder bufferBuilder = tesselator.getBuffer();
            bufferBuilder.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

            for (int quad = 0; quad < ShadowRenderer.count(); quad++) {
                double x0 = ShadowRenderer.get(quad, 0);
                double x1 = ShadowRenderer.get(quad, 1);
                double y0 = ShadowRenderer.get(quad, 2);
                double z0 = ShadowRenderer.get(quad, 3);
                double z1 = ShadowRenderer.get(quad, 4);
                float u0 = ShadowRenderer.get(quad, 5);
                float u1 = ShadowRenderer.get(quad, 6);
                float v0 = ShadowRenderer.get(quad, 7);
                float v1 = ShadowRenderer.get(quad, 8);
                float a = ShadowRenderer.get(quad, 9);

                bufferBuilder.vertex(x0, y0, z0).texture(u0, v0).color(1.0F, 1.0F, 1.0F, a).nextVertex();
                bufferBuilder.vertex(x0, y0, z1).texture(u0, v1).color(1.0F, 1.0F, 1.0F, a).nextVertex();
                bufferBuilder.vertex(x1, y0, z1).texture(u1, v1).color(1.0F, 1.0F, 1.0F, a).nextVertex();
                bufferBuilder.vertex(x1, y0, z0).texture(u1, v0).color(1.0F, 1.0F, 1.0F, a).nextVertex();
            }

            ShadowRenderer.begin();
            tesselator.end();
        }

        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
    }
}
