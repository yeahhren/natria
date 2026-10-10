package net.caffeinemc.mods.sodium.mixin.features.world.light;

import net.caffeinemc.mods.sodium.client.world.RenderLightCache;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {
    @Inject(method = "renderWorld", at = @At("HEAD"))
    private void beginLightCache(float tickDelta, long limitTime, CallbackInfo ci) {
        RenderLightCache.begin();
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void endLightCache(float tickDelta, long limitTime, CallbackInfo ci) {
        RenderLightCache.end();
    }
}
