package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.vertex.VertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VertexBuffer.class)
public class MixinVertexBuffer {
    @Inject(method = "draw", at = @At("HEAD"))
    private void prepareNativeDraw(int mode, CallbackInfo ci) {
        Capturer.prepareNative();
    }
}
