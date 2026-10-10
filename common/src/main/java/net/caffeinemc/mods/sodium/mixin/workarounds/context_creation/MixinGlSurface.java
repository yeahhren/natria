package net.caffeinemc.mods.sodium.mixin.workarounds.context_creation;

import net.caffeinemc.mods.sodium.client.compatibility.workarounds.Workarounds;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.compatibility.checks.ModuleScanner;
import net.caffeinemc.mods.sodium.client.compatibility.checks.PostLaunchChecks;
import net.caffeinemc.mods.sodium.client.compatibility.environment.GlContextInfo;
import net.caffeinemc.mods.sodium.client.compatibility.environment.OsUtils;
import net.caffeinemc.mods.sodium.client.compatibility.workarounds.amd.AmdWorkarounds;
import net.caffeinemc.mods.sodium.client.compatibility.workarounds.nvidia.NvidiaWorkarounds;
import org.lwjgl.opengl.WGL;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.tomgirl.pylon.window.GlSurface;

@Mixin(value = GlSurface.class, remap = false)
public class MixinGlSurface {
    @Unique
    private static final Logger LOGGER = LoggerFactory.getLogger("Natria/Surface");

    @Unique
    private static long wglPrevContext;

    @Unique
    private static boolean hasDonePostLaunchChecks = false;

    @Shadow
    private long window;

    @WrapMethod(method = "createWindow")
    private long wrapCreateWindow(String title, int width, int height, boolean resizable, Operation<Long> original) {
        NvidiaWorkarounds.applyEnvironmentChanges();
        AmdWorkarounds.applyEnvironmentChanges();

        try {
            return original.call(title, width, height, resizable);
        } finally {
            NvidiaWorkarounds.undoEnvironmentChanges();
            AmdWorkarounds.undoEnvironmentChanges();
        }
    }

    @Inject(method = "configureContext", at = @At("TAIL"))
    private void setAdditionalWindowHints(CallbackInfo ci) {
        if (!Workarounds.isWorkaroundEnabled(Workarounds.Reference.NO_ERROR_CONTEXT_UNSUPPORTED)) {
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_NO_ERROR, 1);
        }
    }

    @Unique
    private void doChecksOnce() {
        if (hasDonePostLaunchChecks) {
            return;
        }

        // note the position of this assignment is here to prevent checkModules from running twice when the game renders
        // the last frame before shutting down after checkModules throws an exception and aborts control flow
        hasDonePostLaunchChecks = true;

        GlContextInfo context = GlContextInfo.create();
        LOGGER.info("OpenGL Vendor: {}", context.vendor());
        LOGGER.info("OpenGL Renderer: {}", context.renderer());
        LOGGER.info("OpenGL Version: {}", context.version());
        PostLaunchChecks.onContextInitialized(this.window, context);

        ModuleScanner.checkModules(this.window);
    }

    @Inject(method = "swapBuffers", at = @At(value = "RETURN"))
    private void postSwapBuffers(CallbackInfo ci) {
        this.doChecksOnce();

        // wglGetCurrentContext is only applicable on Windows
        if (OsUtils.getOs() != OsUtils.OperatingSystem.WIN) {
            return;
        }

        if (wglPrevContext == MemoryUtil.NULL) {
            // There is no prior recorded context. Record it.
            wglPrevContext = WGL.wglGetCurrentContext(null);

            return;
        }

        var currentWglContext = WGL.wglGetCurrentContext(null);

        if (wglPrevContext == currentWglContext) {
            // The context has not changed.
            return;
        }

        // record the current context for the next check,
        // we do this here to prevent a duplicate call to checkModules when the game renders on last frame before
        // shutting down after checkModules throws an exception
        wglPrevContext = currentWglContext;

        // Something has decided to replace the OpenGL context, which is not a good sign
        LOGGER.warn("The OpenGL context appears to have been suddenly replaced! Something has likely just injected into the game process.");

        // Likely, this indicates a module was injected into the current process. We should check that
        // nothing problematic was just installed.
        ModuleScanner.checkModules(this.window);
    }
}
