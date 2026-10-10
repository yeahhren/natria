package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.platform.GLX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GLX.class)
public class MixinGLX {
    @Shadow
    public static int GL_TEXTURE1;

    @Inject(method = "multiTexCoord2f", at = @At("HEAD"), cancellable = true)
    private static void captureLightCoord(int target, float u, float v, CallbackInfo ci) {
        if (target != GL_TEXTURE1) {
            return;
        }

        boolean suppress = Capturer.tracking();
        CaptureFixedFunction.setLightCoord(u, v, suppress);

        if (suppress) {
            ci.cancel();
        }
    }

    @Inject(method = "bindFramebuffer", at = @At("HEAD"))
    private static void flushBeforeFramebuffer(int target, int framebuffer, CallbackInfo ci) {
        Capturer.barrier();
    }

    @Inject(method = "useProgram", at = @At("HEAD"))
    private static void trackProgram(int program, CallbackInfo ci) {
        if (Capturer.isRegionActive()) {
            Capturer.setProgramBound(program != 0);
        }
    }
}
