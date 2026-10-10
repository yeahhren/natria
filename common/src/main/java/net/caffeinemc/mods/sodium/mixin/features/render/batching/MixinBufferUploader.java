package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.BufferUploader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BufferUploader.class)
public class MixinBufferUploader {
    @Inject(method = "end", at = @At("HEAD"), cancellable = true)
    private void captureDraw(BufferBuilder builder, CallbackInfo ci) {
        if (Capturer.isRegionActive() && Capturer.trySubmit(builder)) {
            builder.clear();
            ci.cancel();
        }
    }
}
