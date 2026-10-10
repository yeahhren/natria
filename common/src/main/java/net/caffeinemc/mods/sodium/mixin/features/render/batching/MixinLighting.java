package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureMatrices;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.platform.Lighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lighting.class)
public class MixinLighting {
    @Inject(method = "turnOn", at = @At("HEAD"))
    private static void syncMatricesForLights(CallbackInfo ci) {
        if (Capturer.tracking()) {
            CaptureMatrices.applyTopsToGl();
        }
    }

    @Inject(method = "turnOn", at = @At("RETURN"))
    private static void captureLights(CallbackInfo ci) {
        CaptureFixedFunction.updateLights(Capturer.tracking());
    }
}
