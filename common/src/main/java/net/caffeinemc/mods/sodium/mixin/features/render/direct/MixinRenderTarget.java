package net.caffeinemc.mods.sodium.mixin.features.render.direct;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.DirectFramebuffer;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.Tesselator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTarget.class)
public class MixinRenderTarget {
    @Shadow
    public int viewWidth;

    @Shadow
    public int viewHeight;

    @Inject(method = "bindWrite", at = @At("HEAD"), cancellable = true)
    private void bindWindowFramebuffer(boolean setViewport, CallbackInfo ci) {
        if (DirectFramebuffer.isMainTarget((RenderTarget) (Object) this)) {
            GLX.bindFramebuffer(GLX.GL_FRAMEBUFFER, 0);

            if (setViewport) {
                GlStateManager.viewport(0, 0, this.viewWidth, this.viewHeight);
            }

            ci.cancel();
        }
    }

    @WrapOperation(method = "draw(IIZ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/vertex/Tesselator;end()V"))
    private void skipWindowCopy(Tesselator tesselator, Operation<Void> original) {
        if (DirectFramebuffer.isMainTarget((RenderTarget) (Object) this)) {
            BufferBuilder buffer = tesselator.getBuffer();
            buffer.end();
            buffer.clear();
            return;
        }

        original.call(tesselator);
    }
}
