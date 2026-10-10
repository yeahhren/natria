package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.nametag.NameTagRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.VignetteRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidTextures;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.TextureUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureUtil.class)
public class MixinTextureUtil {
    @Inject(method = {
            "uploadTexture(I[III)V",
            "upload([[IIIIIZZ)V",
            "prepare(III)V",
            "prepare(IIII)V"
    }, at = @At("HEAD"))
    private static void flushBeforeUpload(CallbackInfo ci) {
        Capturer.barrier();
    }

    @Inject(method = {
            "uploadTexture(ILjava/awt/image/BufferedImage;)I",
            "upload(ILjava/awt/image/BufferedImage;ZZ)I",
            "upload(ILjava/awt/image/BufferedImage;IIZZ)I"
    }, at = @At("HEAD"))
    private static void flushBeforeImageUpload(CallbackInfoReturnable<Integer> cir) {
        Capturer.barrier();
        VignetteRenderer.invalidate();
    }

    @Inject(method = "deleteTextures", at = @At("HEAD"))
    private static void flushBeforeDelete(int id, CallbackInfo ci) {
        Capturer.barrier();
        Capturer.invalidateRetained();
        VignetteRenderer.invalidate();
        NameTagRenderer.invalidate();
        CaptureFixedFunction.forgetTexture(id);
        CuboidTextures.invalidate(id);
    }

    @Inject(method = { "uploadTexture(I[III)V", "prepare(III)V", "prepare(IIII)V" }, at = @At("HEAD"))
    private static void invalidateArrayLayer(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) int texture) {
        CuboidTextures.invalidate(texture);
    }

    @Inject(method = {
            "uploadTexture(ILjava/awt/image/BufferedImage;)I",
            "upload(ILjava/awt/image/BufferedImage;ZZ)I",
            "upload(ILjava/awt/image/BufferedImage;IIZZ)I"
    }, at = @At("HEAD"))
    private static void invalidateImageArrayLayer(CallbackInfoReturnable<Integer> cir, @Local(argsOnly = true, ordinal = 0) int texture) {
        CuboidTextures.invalidate(texture);
    }

    @Inject(method = "upload([[IIIIIZZ)V", at = @At("HEAD"))
    private static void invalidateBoundArrayLayer(CallbackInfo ci) {
        CuboidTextures.invalidate(GlStateManager.TEXTURES[GlStateManager.texture].texture);
    }

    @Inject(method = "setTextureFilter", at = @At("RETURN"))
    private static void trackFilter(boolean blur, boolean mipmap, CallbackInfo ci) {
        CaptureFixedFunction.setTextureFilter(GlStateManager.TEXTURES[GlStateManager.texture].texture, blur, mipmap);
    }
}
