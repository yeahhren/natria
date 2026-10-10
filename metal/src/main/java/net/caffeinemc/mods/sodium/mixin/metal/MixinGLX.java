package net.caffeinemc.mods.sodium.mixin.metal;

import net.caffeinemc.mods.sodium.client.metal.MetalPresenter;
import net.minecraft.client.render.platform.GLX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GLX.class)
public class MixinGLX {
    @ModifyVariable(method = "bindFramebuffer", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private static int redirectWindowFramebuffer(int framebuffer) {
        return MetalPresenter.resolveFramebuffer(framebuffer);
    }
}
