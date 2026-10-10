package net.caffeinemc.mods.sodium.mixin.features.gui.hooks.fps;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.util.FrameTimeStatistics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GameGui;
import net.minecraft.client.options.GameOptions;
import net.minecraft.text.Formatting;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
public class MixinGameGui {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private long[] sodium$overlayValues;

    @Unique
    private int sodium$overlayFps = -1;

    @Unique
    private String sodium$fpsLine;

    @Unique
    private String sodium$percentileLine;

    @Inject(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/options/GameOptions;debugEnabled:Z", opcode = Opcodes.GETFIELD, ordinal = 0))
    private void renderFpsOverlay(float tickDelta, CallbackInfo ci) {
        if (this.minecraft.options.debugEnabled || !SodiumClientMod.options().advanced.fpsOverlay) {
            return;
        }

        int fps = Minecraft.getCurrentFps();
        long[] values = FrameTimeStatistics.INSTANCE.getOverlayPercentiles();

        if (fps != this.sodium$overlayFps || values != this.sodium$overlayValues || this.sodium$fpsLine == null) {
            this.sodium$overlayFps = fps;
            this.sodium$overlayValues = values;
            this.sodium$fpsLine = fps + " fps";

            if (values != null) {
                this.sodium$percentileLine = Formatting.GRAY + "p50=" + Formatting.RESET + sodium$toFps(values[0])
                        + Formatting.GRAY + " p95=" + Formatting.RESET + sodium$toFps(values[1])
                        + Formatting.GRAY + " 1%=" + Formatting.RESET + sodium$toFps(values[2])
                        + Formatting.GRAY + " fps";
            } else {
                this.sodium$percentileLine = null;
            }
        }

        this.minecraft.textRenderer.drawWithShadow(this.sodium$fpsLine, 2.0F, 2.0F, 0xFFFFFF);

        if (this.sodium$percentileLine != null) {
            this.minecraft.textRenderer.drawWithShadow(this.sodium$percentileLine, 2.0F, 12.0F, 0xFFFFFF);
        }
    }

    @Unique
    private static long sodium$toFps(long nanos) {
        return nanos > 0L ? Math.round(1.0e9 / nanos) : 0L;
    }
}
