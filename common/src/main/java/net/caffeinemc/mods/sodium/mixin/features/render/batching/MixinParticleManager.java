package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class MixinParticleManager {
    @Unique
    private boolean sodium$region;

    @Inject(method = { "render", "renderLit" }, at = @At("HEAD"))
    private void beginParticleRegion(CallbackInfo ci) {
        if (SodiumClientMod.options().performance.batchEntityRendering) {
            this.sodium$region = Capturer.beginRegion();
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void beginParticleInstancing(CallbackInfo ci) {
        Capturer.setParticleInstancing(this.sodium$region);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void endParticleInstancing(CallbackInfo ci) {
        Capturer.setParticleInstancing(false);
    }

    @Inject(method = { "render", "renderLit" }, at = @At("RETURN"))
    private void endParticleRegion(CallbackInfo ci) {
        if (this.sodium$region) {
            this.sodium$region = false;
            Capturer.endRegion();
        }
    }
}
