package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.entity.EntityOcclusion;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.Culler;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class MixinWorldRenderer {
    @Unique
    private boolean sodium$entityRegion;

    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void beginEntityRegion(Entity camera, Culler culler, float tickDelta, CallbackInfo ci) {
        EntityOcclusion.beginFrame();

        if (SodiumClientMod.options().performance.batchEntityRendering) {
            this.sodium$entityRegion = Capturer.beginRegion(true);
        }
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void endEntityRegion(Entity camera, Culler culler, float tickDelta, CallbackInfo ci) {
        if (this.sodium$entityRegion) {
            this.sodium$entityRegion = false;
            Capturer.endRegion();
        }

        EntityOcclusion.issueQueries();
    }
}
