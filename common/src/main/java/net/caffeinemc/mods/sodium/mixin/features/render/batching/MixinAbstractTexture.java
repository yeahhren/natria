package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractTexture.class)
public class MixinAbstractTexture {
    @Shadow
    protected boolean blur;

    @Shadow
    protected boolean mipmap;

    @Inject(method = "setFilter", at = @At("HEAD"), cancellable = true)
    private void skipRedundantFilter(boolean blur, boolean mipmap, CallbackInfo ci) {
        int current = CaptureFixedFunction.getTextureFilter(GlStateManager.TEXTURES[GlStateManager.texture].texture);

        if (current == ((blur ? 1 : 0) | (mipmap ? 2 : 0))) {
            this.blur = blur;
            this.mipmap = mipmap;
            ci.cancel();
        }
    }

    @Inject(method = "setFilter", at = @At("RETURN"))
    private void trackFilter(boolean blur, boolean mipmap, CallbackInfo ci) {
        CaptureFixedFunction.setTextureFilter(GlStateManager.TEXTURES[GlStateManager.texture].texture, blur, mipmap);
    }
}
