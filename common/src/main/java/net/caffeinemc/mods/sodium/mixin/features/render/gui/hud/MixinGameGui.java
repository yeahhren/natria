package net.caffeinemc.mods.sodium.mixin.features.render.gui.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.immediate.text.BatchedTextRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.BlitRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.VignetteRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GameGui;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
public class MixinGameGui extends GuiElement {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = { "renderStatusBars", "renderBossBars" }, at = @At("HEAD"))
    private void beginBlitBatch(CallbackInfo ci) {
        BlitRenderer.begin();
    }

    @Inject(method = { "renderStatusBars", "renderBossBars" }, at = @At("RETURN"))
    private void endBlitBatch(CallbackInfo ci) {
        BlitRenderer.end();
    }

    @WrapOperation(method = { "renderStatusBars", "renderBossBars" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GameGui;drawTexture(IIIIII)V"))
    private void batchBlit(GameGui gui, int x, int y, int u, int v, int width, int height, Operation<Void> original) {
        if (BlitRenderer.isActive()) {
            BlitRenderer.blit(x, y, u, v, width, height, this.drawOffset);
        } else {
            original.call(gui, x, y, u, v, width, height);
        }
    }

    @Inject(method = "renderBossBars", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderer;drawWithShadow(Ljava/lang/String;FFI)I"))
    private void flushBlitsBeforeText(CallbackInfo ci) {
        BlitRenderer.flush();
    }

    @Inject(method = "renderXpBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 0))
    private void beginXpText(Window window, int x, CallbackInfo ci) {
        ((BatchedTextRenderer) this.minecraft.textRenderer).sodium$beginDeferred();
    }

    @Inject(method = "renderXpBar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 4, shift = At.Shift.AFTER))
    private void endXpText(Window window, int x, CallbackInfo ci) {
        ((BatchedTextRenderer) this.minecraft.textRenderer).sodium$endDeferred();
    }

    @Inject(method = "renderScoreboardObjective", at = @At("HEAD"))
    private void beginScoreboardText(ScoreboardObjective objective, Window window, CallbackInfo ci) {
        ((BatchedTextRenderer) this.minecraft.textRenderer).sodium$beginDeferred();
    }

    @Inject(method = "renderScoreboardObjective", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GameGui;fill(IIIII)V"))
    private void flushScoreboardText(ScoreboardObjective objective, Window window, CallbackInfo ci) {
        ((BatchedTextRenderer) this.minecraft.textRenderer).sodium$flush();
    }

    @Inject(method = "renderScoreboardObjective", at = @At("RETURN"))
    private void endScoreboardText(ScoreboardObjective objective, Window window, CallbackInfo ci) {
        ((BatchedTextRenderer) this.minecraft.textRenderer).sodium$endDeferred();
    }

    @WrapOperation(method = "renderVignette", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/vertex/Tesselator;end()V"))
    private void cullVignette(Tesselator tesselator, Operation<Void> original, float brightness, Window window) {
        if (!VignetteRenderer.render(tesselator, window.getWidth(), window.getHeight())) {
            original.call(tesselator);
        }
    }
}
