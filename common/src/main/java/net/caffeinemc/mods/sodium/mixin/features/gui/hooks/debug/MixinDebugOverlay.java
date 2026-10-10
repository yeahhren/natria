package net.caffeinemc.mods.sodium.mixin.features.gui.hooks.debug;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.SodiumDebugEntry;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.util.FrameTimeStatistics;
import net.caffeinemc.mods.sodium.client.util.MathUtil;
import net.caffeinemc.mods.sodium.client.util.NativeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.overlay.DebugOverlay;
import net.minecraft.client.render.Window;
import net.minecraft.text.Formatting;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.management.ManagementFactory;
import java.util.List;

@Mixin(DebugOverlay.class)
public abstract class MixinDebugOverlay {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private boolean showReducedInfo() {
        throw new AssertionError();
    }

    @Inject(method = "getGameInfo", at = @At("RETURN"))
    private void sodium$insertFpsPercentiles(CallbackInfoReturnable<List<String>> cir) {
        var results = FrameTimeStatistics.INSTANCE.get();

        if (results == null || results.isEmpty()) {
            return;
        }

        List<String> leftLines = cir.getReturnValue();

        int insertAt = 0;
        for (int i = 0; i < leftLines.size(); i++) {
            String line = leftLines.get(i);
            if (line != null && line.contains(" fps (")) {
                insertAt = i + 1;
                break;
            }
        }

        var sb = new StringBuilder();
        for (var entry : results.reference2LongEntrySet()) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            long ns = entry.getLongValue();
            sb.append(Formatting.GRAY)
                    .append(entry.getKey().name()).append('=')
                    .append(Formatting.RESET)
                    .append(sodium$nanosToFps(ns));
        }

        sb.append(Formatting.GRAY).append(" fps");

        leftLines.add(insertAt, sb.toString());
    }

    @Unique
    private static long sodium$nanosToFps(long ns) {
        return ns > 0L ? Math.round(1.0e9 / ns) : 0L;
    }

    @Inject(method = "getSystemInfo", at = @At("RETURN"))
    private void sodium$addSystemInfo(CallbackInfoReturnable<List<String>> cir) {
        List<String> lines = cir.getReturnValue();

        lines.add(Math.min(3, lines.size()), "Off-Heap: +" + MathUtil.toMib(sodium$getNativeMemoryUsage()) + "MB");
        lines.add("");

        SodiumDebugEntry.display(lines, !this.showReducedInfo() && this.minecraft.options.debugProfilerEnabled);
    }

    @Unique
    private static long sodium$getNativeMemoryUsage() {
        return ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getUsed() + NativeBuffer.getTotalAllocated();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void sodium$renderBufferArenaOverlay(Window window, CallbackInfo ci) {
        var renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer != null && this.minecraft.options.debugProfilerEnabled) {
            GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(this.minecraft);
            renderer.renderBufferDebug(graphics);
            graphics.end();
        }
    }
}
