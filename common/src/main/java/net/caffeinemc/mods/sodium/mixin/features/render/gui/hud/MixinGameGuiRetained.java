package net.caffeinemc.mods.sodium.mixin.features.render.gui.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.GlStateRecord;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment.RetainedSet;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment.RetainedTiming;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GameGui;
import net.minecraft.client.gui.overlay.DebugOverlay;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.Window;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
public class MixinGameGuiRetained {
    @Unique
    private static final long DEBUG_INTERVAL = 50_000_000L;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private int ticks;

    @Shadow
    @Final
    private DebugOverlay debugOverlay;

    @Unique
    private GlStateRecord sodium$earlyState;

    @Unique
    private GlStateRecord sodium$debugState;

    @Unique
    private GlStateRecord sodium$endState;

    @Unique
    private RetainedSet sodium$recording;

    @Unique
    private boolean sodium$segmentsValid;

    @Unique
    private boolean sodium$builtWithDebug;

    @Unique
    private long sodium$builtAt;

    @Unique
    private int sodium$builtTicks;

    @Unique
    private Screen sodium$builtScreen;

    @Unique
    private int sodium$builtWidth;

    @Unique
    private int sodium$builtHeight;

    @Unique
    private int sodium$builtPerspective;

    @Unique
    private long sodium$debugBuiltAt;

    @Unique
    private int sodium$debugTicks;

    @Unique
    private boolean sodium$enabled() {
        return SodiumClientMod.options().performance.retainedHud && SodiumClientMod.options().performance.batchGuiRendering
                && Capturer.isRegionActive();
    }

    @Unique
    private boolean sodium$canReplay() {
        return this.sodium$segmentsValid
                && this.sodium$endState != null
                && Capturer.HUD.isValid()
                && Capturer.HUD_LATE.isValid()
                && this.sodium$builtWithDebug == this.minecraft.options.debugEnabled
                && this.sodium$builtTicks == this.ticks
                && this.sodium$builtScreen == this.minecraft.screen
                && this.sodium$builtWidth == this.minecraft.width
                && this.sodium$builtHeight == this.minecraft.height
                && this.sodium$builtPerspective == this.minecraft.options.perspective
                && RetainedTiming.isFresh(this.sodium$builtAt);
    }

    @Unique
    private boolean sodium$debugFresh() {
        return this.sodium$debugState != null
                && Capturer.DEBUG.isValid()
                && this.sodium$debugTicks == this.ticks
                && System.nanoTime() - this.sodium$debugBuiltAt < DEBUG_INTERVAL;
    }

    @Unique
    private void sodium$renderDebug(Window window) {
        if (this.sodium$debugFresh() && Capturer.replayRetained(Capturer.DEBUG)) {
            this.sodium$debugState.apply();
            return;
        }

        boolean recording = Capturer.beginRetained(Capturer.DEBUG);
        this.debugOverlay.render(window);

        if (recording && Capturer.endRetained()) {
            if (this.sodium$debugState == null) {
                this.sodium$debugState = new GlStateRecord();
            }

            this.sodium$debugState.capture();
            this.sodium$debugBuiltAt = System.nanoTime();
            this.sodium$debugTicks = this.ticks;
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void replayRetained(float tickDelta, CallbackInfo ci) {
        if (!this.sodium$enabled() || !this.sodium$canReplay()) {
            return;
        }

        this.minecraft.gameRenderer.setupGuiState();

        if (!Capturer.replayRetained(Capturer.HUD)) {
            return;
        }

        if (this.minecraft.options.debugEnabled) {
            this.sodium$earlyState.apply();
            this.sodium$renderDebug(new Window(this.minecraft));
        }

        Capturer.replayRetained(Capturer.HUD_LATE);
        this.sodium$endState.apply();
        ci.cancel();
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;setupGuiState()V", shift = At.Shift.AFTER))
    private void beginRetained(float tickDelta, CallbackInfo ci) {
        this.sodium$recording = null;
        this.sodium$segmentsValid = false;

        if (this.sodium$enabled() && Capturer.beginRetained(Capturer.HUD)) {
            this.sodium$recording = Capturer.HUD;
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/overlay/DebugOverlay;render(Lnet/minecraft/client/render/Window;)V"))
    private void renderDebugRetained(DebugOverlay overlay, Window window, Operation<Void> original) {
        if (this.sodium$recording != Capturer.HUD) {
            original.call(overlay, window);
            return;
        }

        this.sodium$recording = null;

        if (!Capturer.endRetained()) {
            original.call(overlay, window);
            return;
        }

        if (this.sodium$earlyState == null) {
            this.sodium$earlyState = new GlStateRecord();
        }

        this.sodium$earlyState.capture();
        this.sodium$renderDebug(window);

        if (Capturer.beginRetained(Capturer.HUD_LATE)) {
            this.sodium$recording = Capturer.HUD_LATE;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void endRetained(float tickDelta, CallbackInfo ci) {
        RetainedSet recording = this.sodium$recording;

        if (recording == null) {
            return;
        }

        this.sodium$recording = null;

        if (!Capturer.endRetained()) {
            return;
        }

        if (recording == Capturer.HUD) {
            Capturer.clearRetained(Capturer.HUD_LATE);

            if (this.sodium$earlyState == null) {
                this.sodium$earlyState = new GlStateRecord();
            }
        }

        if (this.sodium$endState == null) {
            this.sodium$endState = new GlStateRecord();
        }

        this.sodium$endState.capture();
        this.sodium$segmentsValid = true;
        this.sodium$builtWithDebug = this.minecraft.options.debugEnabled;
        this.sodium$builtAt = System.nanoTime();
        this.sodium$builtTicks = this.ticks;
        this.sodium$builtScreen = this.minecraft.screen;
        this.sodium$builtWidth = this.minecraft.width;
        this.sodium$builtHeight = this.minecraft.height;
        this.sodium$builtPerspective = this.minecraft.options.perspective;
    }
}
