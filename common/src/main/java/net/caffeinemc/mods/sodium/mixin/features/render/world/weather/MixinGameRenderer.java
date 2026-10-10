package net.caffeinemc.mods.sodium.mixin.features.render.world.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.BufferUploader;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.entity.Entity;
import net.minecraft.resource.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(GameRenderer.class)
public abstract class MixinGameRenderer {
    @Shadow
    @Final
    private static Identifier RAIN_TEXTURE_LOCATION;

    @Shadow
    @Final
    private static Identifier SNOW_TEXTURE_LOCATION;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private Random random;

    @Shadow
    private int ticks;

    @Shadow
    private float[] rainSizeX;

    @Shadow
    private float[] rainSizeZ;

    @Shadow
    public abstract void enableLightMap();

    @Shadow
    public abstract void disableLightMap();

    @Unique
    private final BufferBuilder rainBuffer = new BufferBuilder(65536);

    @Unique
    private final BufferBuilder snowBuffer = new BufferBuilder(65536);

    @Unique
    private final BufferUploader weatherUploader = new BufferUploader();

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
    private void renderWeatherBatched(float tickDelta, CallbackInfo ci) {
        ci.cancel();

        float rain = this.minecraft.world.getRain(tickDelta);

        if (rain <= 0.0F) {
            return;
        }

        this.enableLightMap();

        Entity entity = this.minecraft.getCamera();
        World world = this.minecraft.world;
        int cameraBlockX = MathHelper.floor(entity.x);
        int cameraBlockY = MathHelper.floor(entity.y);
        int cameraBlockZ = MathHelper.floor(entity.z);

        GlStateManager.disableCull();
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);

        double cameraX = entity.prevX + (entity.x - entity.prevX) * tickDelta;
        double cameraY = entity.prevY + (entity.y - entity.prevY) * tickDelta;
        double cameraZ = entity.prevZ + (entity.z - entity.prevZ) * tickDelta;
        int cameraFloorY = MathHelper.floor(cameraY);
        int radius = this.minecraft.options.fancyGraphics ? 10 : 5;
        float time = this.ticks + tickDelta;

        BufferBuilder rainBuffer = this.rainBuffer;
        BufferBuilder snowBuffer = this.snowBuffer;
        boolean hasRain = false;
        boolean hasSnow = false;

        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int z = cameraBlockZ - radius; z <= cameraBlockZ + radius; z++) {
            for (int x = cameraBlockX - radius; x <= cameraBlockX + radius; x++) {
                int index = (z - cameraBlockZ + 16) * 32 + x - cameraBlockX + 16;
                double sizeX = this.rainSizeX[index] * 0.5;
                double sizeZ = this.rainSizeZ[index] * 0.5;
                pos.set(x, 0, z);
                Biome biome = world.getBiome(pos);

                if (!biome.isRainy() && !biome.isSnowy()) {
                    continue;
                }

                int precipitationY = world.getPrecipitationHeight(pos).getY();
                int minY = Math.max(cameraBlockY - radius, precipitationY);
                int maxY = Math.max(cameraBlockY + radius, precipitationY);
                int lightY = Math.max(precipitationY, cameraFloorY);

                if (minY == maxY) {
                    continue;
                }

                this.random.setSeed(x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761);
                pos.set(x, minY, z);
                float temperature = biome.getTemperature(pos);

                if (world.getBiomeSource().adjustTemperatureForHeight(temperature, precipitationY) >= 0.15F) {
                    if (!hasRain) {
                        hasRain = true;
                        rainBuffer.begin(7, DefaultVertexFormat.PARTICLE);
                        rainBuffer.offset(-cameraX, -cameraY, -cameraZ);
                    }

                    double scroll = ((double) (this.ticks + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 31) + tickDelta) / 32.0 * (3.0 + this.random.nextDouble());
                    double dx = x + 0.5F - entity.x;
                    double dz = z + 0.5F - entity.z;
                    float distance = MathHelper.sqrt(dx * dx + dz * dz) / radius;
                    float alpha = ((1.0F - distance * distance) * 0.5F + 0.5F) * rain;
                    pos.set(x, lightY, z);
                    int light = world.getLightColor(pos, 0);
                    int skyLight = light >> 16 & 65535;
                    int blockLight = light & 65535;

                    rainBuffer.vertex(x - sizeX + 0.5, minY, z - sizeZ + 0.5).texture(0.0, minY * 0.25 + scroll).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    rainBuffer.vertex(x + sizeX + 0.5, minY, z + sizeZ + 0.5).texture(1.0, minY * 0.25 + scroll).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    rainBuffer.vertex(x + sizeX + 0.5, maxY, z + sizeZ + 0.5).texture(1.0, maxY * 0.25 + scroll).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    rainBuffer.vertex(x - sizeX + 0.5, maxY, z - sizeZ + 0.5).texture(0.0, maxY * 0.25 + scroll).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                } else {
                    if (!hasSnow) {
                        hasSnow = true;
                        snowBuffer.begin(7, DefaultVertexFormat.PARTICLE);
                        snowBuffer.offset(-cameraX, -cameraY, -cameraZ);
                    }

                    double scroll = ((this.ticks & 511) + tickDelta) / 512.0F;
                    double driftU = this.random.nextDouble() + time * 0.01 * (float) this.random.nextGaussian();
                    double driftV = this.random.nextDouble() + time * (float) this.random.nextGaussian() * 0.001;
                    double dx = x + 0.5F - entity.x;
                    double dz = z + 0.5F - entity.z;
                    float distance = MathHelper.sqrt(dx * dx + dz * dz) / radius;
                    float alpha = ((1.0F - distance * distance) * 0.3F + 0.5F) * rain;
                    pos.set(x, lightY, z);
                    int light = (world.getLightColor(pos, 0) * 3 + 15728880) / 4;
                    int skyLight = light >> 16 & 65535;
                    int blockLight = light & 65535;

                    snowBuffer.vertex(x - sizeX + 0.5, minY, z - sizeZ + 0.5).texture(0.0 + driftU, minY * 0.25 + scroll + driftV).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    snowBuffer.vertex(x + sizeX + 0.5, minY, z + sizeZ + 0.5).texture(1.0 + driftU, minY * 0.25 + scroll + driftV).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    snowBuffer.vertex(x + sizeX + 0.5, maxY, z + sizeZ + 0.5).texture(1.0 + driftU, maxY * 0.25 + scroll + driftV).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                    snowBuffer.vertex(x - sizeX + 0.5, maxY, z - sizeZ + 0.5).texture(0.0 + driftU, maxY * 0.25 + scroll + driftV).color(1.0F, 1.0F, 1.0F, alpha).texture(skyLight, blockLight).nextVertex();
                }
            }
        }

        if (hasRain) {
            this.minecraft.getTextureManager().bind(RAIN_TEXTURE_LOCATION);
            rainBuffer.offset(0.0, 0.0, 0.0);
            rainBuffer.end();
            this.weatherUploader.end(rainBuffer);
        }

        if (hasSnow) {
            this.minecraft.getTextureManager().bind(SNOW_TEXTURE_LOCATION);
            snowBuffer.offset(0.0, 0.0, 0.0);
            snowBuffer.end();
            this.weatherUploader.end(snowBuffer);
        }

        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        this.disableLightMap();
    }
}
