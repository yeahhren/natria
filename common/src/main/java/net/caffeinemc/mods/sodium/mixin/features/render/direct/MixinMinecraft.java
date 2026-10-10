package net.caffeinemc.mods.sodium.mixin.features.render.direct;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.DirectFramebuffer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.chat.ChatGui;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.opengl.GL11;

import java.io.File;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Shadow
    public WorldRenderer worldRenderer;

    @Unique
    private boolean sodium$clearDeferred;

    @WrapWithCondition(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GlStateManager;clear(I)V"))
    private boolean beginDirectFrame(int mask) {
        Capturer.resetFrame();
        boolean outlines = this.worldRenderer != null && ((WorldRendererAccessor) this.worldRenderer).sodium$shouldRenderEntityOutlines();
        DirectFramebuffer.beginFrame((Minecraft) (Object) this, outlines);

        this.sodium$clearDeferred = GLX.useFbo() && !DirectFramebuffer.isActive();

        return !this.sodium$clearDeferred;
    }

    @Inject(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/pipeline/RenderTarget;draw(II)V"))
    private void clearBeforeBlit(CallbackInfo ci) {
        if (this.sodium$clearDeferred) {
            this.sodium$clearDeferred = false;
            GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        }
    }

    @Inject(method = "runGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/pipeline/RenderTarget;unbindWrite()V"))
    private void endDirectFrame(CallbackInfo ci) {
        DirectFramebuffer.endFrame((Minecraft) (Object) this);
    }

    @WrapOperation(method = "handleGuiKeyBindings", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Screenshot;take(Ljava/io/File;IILnet/minecraft/client/render/pipeline/RenderTarget;)Lnet/minecraft/text/Text;"))
    private Text deferScreenshot(File directory, int width, int height, RenderTarget target, Operation<Text> original) {
        if (DirectFramebuffer.isMainTarget(target)) {
            return DirectFramebuffer.deferScreenshot();
        }

        return original.call(directory, width, height, target);
    }

    @WrapWithCondition(method = "handleGuiKeyBindings", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/chat/ChatGui;addMessage(Lnet/minecraft/text/Text;)V"))
    private boolean skipDeferredMessage(ChatGui chat, Text message) {
        return message != DirectFramebuffer.DEFERRED_SCREENSHOT;
    }
}
