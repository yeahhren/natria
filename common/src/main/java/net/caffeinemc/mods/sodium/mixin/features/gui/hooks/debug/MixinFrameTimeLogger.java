package net.caffeinemc.mods.sodium.mixin.features.gui.hooks.debug;

import net.caffeinemc.mods.sodium.client.util.FrameTimeStatistics;
import net.minecraft.client.FrameTimeLogger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FrameTimeLogger.class)
public class MixinFrameTimeLogger {
    @Inject(method = "log", at = @At("HEAD"))
    private void sodium$captureFrameDuration(long frameDuration, CallbackInfo ci) {
        FrameTimeStatistics.INSTANCE.logSample(frameDuration);
    }
}
