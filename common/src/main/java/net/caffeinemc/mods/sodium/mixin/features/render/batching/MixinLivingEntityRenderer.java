package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.living.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;

@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @Shadow
    protected FloatBuffer tintBuffer;

    @Inject(method = "setupOverlayColor(Lnet/minecraft/entity/living/LivingEntity;FZ)Z", at = @At("RETURN"))
    private void captureOverlay(LivingEntity entity, float tickDelta, boolean alwaysRender, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            FloatBuffer tint = this.tintBuffer;
            CaptureFixedFunction.setOverlay(tint.get(0), tint.get(1), tint.get(2), tint.get(3));
        }
    }

    @Inject(method = "tearDownOverlayColor", at = @At("HEAD"))
    private void clearOverlay(CallbackInfo ci) {
        CaptureFixedFunction.clearOverlay();
    }
}
