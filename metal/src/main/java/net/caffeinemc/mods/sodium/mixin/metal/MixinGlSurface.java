package net.caffeinemc.mods.sodium.mixin.metal;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.metal.MetalPresenter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tomgirl.pylon.window.GlSurface;

@Mixin(value = GlSurface.class, remap = false)
public class MixinGlSurface {
    @Shadow
    private long window;

    @Unique
    private boolean sodium$vsync;

    @WrapOperation(method = "swapBuffers", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_GL_SwapWindow(J)Z"))
    private boolean presentWithMetal(long window, Operation<Boolean> original) {
        if (MetalPresenter.present(window, this.sodium$vsync)) {
            return true;
        }

        return original.call(window);
    }

    @Inject(method = "setVSyncEnabled", at = @At("HEAD"))
    private void trackVSync(boolean enabled, CallbackInfo ci) {
        this.sodium$vsync = enabled;
        MetalPresenter.setVSync(enabled);
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void shutdownMetal(CallbackInfo ci) {
        MetalPresenter.shutdown();
    }
}
