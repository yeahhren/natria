package net.caffeinemc.mods.sodium.mixin.features.render.world.clouds;

import net.caffeinemc.mods.sodium.client.render.immediate.CloudRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class MixinWorldRenderer {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private ClientWorld world;

    @Shadow
    private int ticks;

    @Unique
    private final CloudRenderer cloudRenderer = new CloudRenderer();

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void onRenderClouds(float tickDelta, int anaglyphRenderPass, CallbackInfo ci) {
        ci.cancel();

        if (this.minecraft.world.dimension.isNatural()) {
            this.cloudRenderer.render(this.minecraft, this.world, this.ticks, tickDelta, anaglyphRenderPass, this.minecraft.options.getCloudRenderMode() == 2);
        }
    }
}
