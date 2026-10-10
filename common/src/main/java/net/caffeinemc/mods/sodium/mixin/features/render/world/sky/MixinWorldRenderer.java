package net.caffeinemc.mods.sodium.mixin.features.render.world.sky;

import net.minecraft.client.Minecraft;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class MixinWorldRenderer {
    @Shadow
    @Final
    private Minecraft minecraft;

    /**
     * <p>Prevents the sky layer from rendering when the fog distance is reduced
     * from the default. This helps prevent situations where the sky can be seen
     * through chunks culled by fog occlusion. This also fixes the vanilla issue
     * <a href="https://bugs.mojang.com/browse/MC-152504">MC-152504</a> since it
     * is also caused by being able to see the sky through invisible chunks.</p>
     *
     * <p>However, this fix comes with some caveats. When underwater, it becomes
     * impossible to see the sun, stars, and moon since the sky is not rendered.
     * While this does not exactly match the vanilla game, it is consistent with
     * what Bedrock Edition does, so it can be considered vanilla-style. This is
     * also more "correct" in the sense that underwater fog is applied to chunks
     * outside of water, so the fog should also be covering the sun and sky.</p>
     */
    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void preRenderSky(float tickDelta, int anaglyphRenderPass, CallbackInfo ci) {
        Entity camera = this.minecraft.getCamera();

        if (camera != null && this.minecraft.world != null &&
                Camera.getBlockInside(this.minecraft.world, camera, tickDelta).getMaterial().isLiquid()) {
            ci.cancel();
        }
    }
}
