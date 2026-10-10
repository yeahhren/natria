package net.caffeinemc.mods.sodium.mixin.features.world.light;

import net.caffeinemc.mods.sodium.client.world.RenderLightCache;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.dimension.Dimension;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(World.class)
public abstract class MixinWorld {
    @Shadow
    @Final
    public boolean isClient;

    @Shadow
    @Final
    public Dimension dimension;

    @Shadow
    public abstract int getBrightness(LightType type, BlockPos pos);

    @Shadow
    public abstract int getRawBrightness(BlockPos pos);

    @Overwrite
    public int getLightColor(BlockPos pos, int blockLight) {
        int pair;

        if (this.isClient && RenderLightCache.isActive()) {
            long key = pos.toLong();
            int slot = RenderLightCache.slot(key);

            if (RenderLightCache.LIGHT.has(key, slot)) {
                pair = RenderLightCache.LIGHT.get(slot);
            } else {
                pair = (this.getBrightness(LightType.SKY, pos) << 16) | this.getBrightness(LightType.BLOCK, pos);
                RenderLightCache.LIGHT.put(key, slot, pair);
            }
        } else {
            pair = (this.getBrightness(LightType.SKY, pos) << 16) | this.getBrightness(LightType.BLOCK, pos);
        }

        return ((pair >>> 16) << 20) | (Math.max(pair & 0xFFFF, blockLight) << 4);
    }

    @Overwrite
    public float getBrightness(BlockPos pos) {
        if (this.isClient && RenderLightCache.isActive()) {
            long key = pos.toLong();
            int slot = RenderLightCache.slot(key);

            if (RenderLightCache.BRIGHTNESS.has(key, slot)) {
                return Float.intBitsToFloat(RenderLightCache.BRIGHTNESS.get(slot));
            }

            float value = this.dimension.getBrightnessTable()[this.getRawBrightness(pos)];
            RenderLightCache.BRIGHTNESS.put(key, slot, Float.floatToRawIntBits(value));

            return value;
        }

        return this.dimension.getBrightnessTable()[this.getRawBrightness(pos)];
    }
}
