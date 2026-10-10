package net.caffeinemc.mods.sodium.mixin.features.world.light;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.world.RenderLightCache;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(World.class)
public class MixinWorld {
    @Shadow
    @Final
    public boolean isClient;

    @WrapMethod(method = "getLightColor")
    private int cacheLightColor(BlockPos pos, int blockLight, Operation<Integer> original) {
        if (!this.isClient || !RenderLightCache.isActive()) {
            return original.call(pos, blockLight);
        }

        long key = RenderLightCache.colorKey(pos, blockLight);
        int slot = RenderLightCache.colorSlot(key);

        if (RenderLightCache.hasColor(key, slot)) {
            return RenderLightCache.getColor(slot);
        }

        int value = original.call(pos, blockLight);
        RenderLightCache.putColor(key, slot, value);

        return value;
    }

    @WrapMethod(method = "getBrightness(Lnet/minecraft/util/math/BlockPos;)F")
    private float cacheBrightness(BlockPos pos, Operation<Float> original) {
        if (!this.isClient || !RenderLightCache.isActive()) {
            return original.call(pos);
        }

        long key = pos.toLong();
        int slot = RenderLightCache.brightnessSlot(key);

        if (RenderLightCache.hasBrightness(key, slot)) {
            return RenderLightCache.getBrightness(slot);
        }

        float value = original.call(pos);
        RenderLightCache.putBrightness(key, slot, value);

        return value;
    }
}
