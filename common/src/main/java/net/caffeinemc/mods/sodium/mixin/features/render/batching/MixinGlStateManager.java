package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.caffeinemc.mods.sodium.client.render.immediate.nametag.NameTagRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.VignetteRenderer;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.GlStateResync;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidTextures;
import net.minecraft.client.render.platform.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.FloatBuffer;

@Mixin(GlStateManager.class)
public class MixinGlStateManager {
    @WrapWithCondition(method = "matrixMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glMatrixMode(I)V"))
    private static boolean captureMatrixMode(int mode) {
        return Capturer.onMatrixMode(mode);
    }

    @WrapWithCondition(method = "loadIdentity", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glLoadIdentity()V"))
    private static boolean captureLoadIdentity() {
        return Capturer.onLoadIdentity();
    }

    @WrapWithCondition(method = "pushMatrix", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glPushMatrix()V"))
    private static boolean capturePushMatrix() {
        return Capturer.onPushMatrix();
    }

    @WrapWithCondition(method = "popMatrix", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glPopMatrix()V"))
    private static boolean capturePopMatrix() {
        return Capturer.onPopMatrix();
    }

    @WrapWithCondition(method = "getFloat", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glGetFloat(ILjava/nio/FloatBuffer;)V"))
    private static boolean captureGetFloat(int name, FloatBuffer buffer) {
        return Capturer.onGetFloat(name, buffer);
    }

    @WrapWithCondition(method = "ortho", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glOrtho(DDDDDD)V"))
    private static boolean captureOrtho(double left, double right, double bottom, double top, double near, double far) {
        return Capturer.onOrtho(left, right, bottom, top, near, far);
    }

    @WrapWithCondition(method = "rotatef", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glRotatef(FFFF)V"))
    private static boolean captureRotate(float angle, float x, float y, float z) {
        return Capturer.onRotate(angle, x, y, z);
    }

    @WrapWithCondition(method = "scalef", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glScalef(FFF)V"))
    private static boolean captureScalef(float x, float y, float z) {
        return Capturer.onScale(x, y, z);
    }

    @WrapWithCondition(method = "scaled", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glScaled(DDD)V"))
    private static boolean captureScaled(double x, double y, double z) {
        return Capturer.onScale((float) x, (float) y, (float) z);
    }

    @WrapWithCondition(method = "translatef", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTranslatef(FFF)V"))
    private static boolean captureTranslatef(float x, float y, float z) {
        return Capturer.onTranslate(x, y, z);
    }

    @WrapWithCondition(method = "translated", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTranslated(DDD)V"))
    private static boolean captureTranslated(double x, double y, double z) {
        return Capturer.onTranslate((float) x, (float) y, (float) z);
    }

    @WrapWithCondition(method = "multMatrix", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glMultMatrix(Ljava/nio/FloatBuffer;)V"))
    private static boolean captureMultMatrix(FloatBuffer matrix) {
        return Capturer.onMultMatrix(matrix);
    }

    @WrapWithCondition(method = "callList", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glCallList(I)V"))
    private static boolean prepareCallList(int list) {
        Capturer.prepareNative();
        return true;
    }

    @Inject(method = { "clear", "viewport", "clearColor(FFFF)V", "clearDepth" }, at = @At("HEAD"))
    private static void flushBeforeTargetChange(CallbackInfo ci) {
        Capturer.barrier();
    }

    @Inject(method = "deleteTextures", at = @At("HEAD"))
    private static void flushBeforeDelete(int texture, CallbackInfo ci) {
        Capturer.barrier();
        Capturer.invalidateRetained();
        VignetteRenderer.invalidate();
        NameTagRenderer.invalidate();
        CaptureFixedFunction.forgetTexture(texture);
        CuboidTextures.invalidate(texture);
    }

    @Inject(method = "pushLightingAttributes", at = @At("HEAD"))
    private static void pushLights(CallbackInfo ci) {
        CaptureFixedFunction.pushLights();
    }

    @Inject(method = "popAttributes", at = @At("HEAD"))
    private static void popLights(CallbackInfo ci) {
        CaptureFixedFunction.popLights();
    }

    @Inject(method = "popAttributes", at = @At("RETURN"))
    private static void resyncAfterPop(CallbackInfo ci) {
        GlStateResync.resyncEnablesAndLighting();
    }
}
