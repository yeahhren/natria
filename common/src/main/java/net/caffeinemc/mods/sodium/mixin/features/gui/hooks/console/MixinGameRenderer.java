package net.caffeinemc.mods.sodium.mixin.features.gui.hooks.console;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.console.ConsoleHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "render(FJ)V", at = @At("RETURN"))
    private void onRender(float tickDelta, long startTime, CallbackInfo ci) {
        if (this.minecraft.skipGameRender) {
            return;
        }

        this.minecraft.profiler.push("sodium_console_overlay");

        GuiGraphicsExtractor drawContext = new GuiGraphicsExtractor(this.minecraft);
        ConsoleHooks.render(drawContext, System.nanoTime() / 1.0E9D);
        drawContext.end();

        this.minecraft.profiler.pop();
    }
}
