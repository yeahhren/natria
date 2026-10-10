package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.gui.screen.menu.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TitleScreen.class)
public class MixinTitleScreen {
    @WrapWithCondition(method = "drawBackgroundImage", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glCopyTexSubImage2D(IIIIIIII)V"))
    private boolean flushBeforeCopy(int target, int level, int xOffset, int yOffset, int x, int y, int width, int height) {
        Capturer.prepareNative();
        return true;
    }
}
