package net.caffeinemc.mods.sodium.client.render;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;

// This exists mainly for Apple GPUs where framebuffers are not so free
// When conditions are met, we can use a direct path without needing to do a useless framebuffer
// change and an extra blit
public class DirectFramebuffer {
    public static final Text DEFERRED_SCREENSHOT = new LiteralText("");

    private static boolean active;
    private static boolean screenshotPending;

    public static boolean isActive() {
        return active;
    }

    public static boolean isMainTarget(RenderTarget target) {
        return active && target == Minecraft.getInstance().getRenderTarget();
    }

    public static void beginFrame(Minecraft minecraft, boolean outlines) {
        var options = SodiumClientMod.options();

        active = options.performance.directFramebufferRendering
                && GLX.useFbo()
                && !screenshotPending
                && !options.quality.improvedTransparency
                && !minecraft.gameRenderer.hasShader()
                && !outlines;
    }

    public static void endFrame(Minecraft minecraft) {
        if (screenshotPending && !active) {
            screenshotPending = false;
            minecraft.gui.getChat().addMessage(Screenshot.take(minecraft.gameDir, minecraft.width, minecraft.height, minecraft.getRenderTarget()));
        }
    }

    public static Text deferScreenshot() {
        screenshotPending = true;
        return DEFERRED_SCREENSHOT;
    }
}
