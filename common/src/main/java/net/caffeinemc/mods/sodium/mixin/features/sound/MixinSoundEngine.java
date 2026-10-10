package net.caffeinemc.mods.sodium.mixin.features.sound;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.sound.system.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
public class MixinSoundEngine {
    @Unique
    private static final long MIN_INTERVAL = 4_000_000L;

    @Unique
    private long sodium$lastPositionTime;

    @Unique
    private long sodium$lastOrientationTime;

    @Unique
    private final float[] sodium$position = new float[] { Float.NaN, Float.NaN, Float.NaN };

    @Unique
    private final float[] sodium$orientation = new float[] { Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN };

    @WrapWithCondition(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/system/SoundEngine$System;setListenerPosition(FFF)V"))
    private boolean throttlePosition(SoundEngine.System system, float x, float y, float z) {
        float[] last = this.sodium$position;

        if (last[0] == x && last[1] == y && last[2] == z) {
            return false;
        }

        long now = System.nanoTime();

        if (now - this.sodium$lastPositionTime < MIN_INTERVAL) {
            return false;
        }

        this.sodium$lastPositionTime = now;
        last[0] = x;
        last[1] = y;
        last[2] = z;

        return true;
    }

    @WrapWithCondition(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sound/system/SoundEngine$System;setListenerOrientation(FFFFFF)V"))
    private boolean throttleOrientation(SoundEngine.System system, float lookX, float lookY, float lookZ, float upX, float upY, float upZ) {
        float[] last = this.sodium$orientation;

        if (last[0] == lookX && last[1] == lookY && last[2] == lookZ && last[3] == upX && last[4] == upY && last[5] == upZ) {
            return false;
        }

        long now = System.nanoTime();

        if (now - this.sodium$lastOrientationTime < MIN_INTERVAL) {
            return false;
        }

        this.sodium$lastOrientationTime = now;
        last[0] = lookX;
        last[1] = lookY;
        last[2] = lookZ;
        last[3] = upX;
        last[4] = upY;
        last[5] = upZ;

        return true;
    }
}
