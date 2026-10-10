package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.gui.screen.game.inventory.EnchantingTableScreen;
import net.minecraft.client.gui.screen.menu.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({ TitleScreen.class, EnchantingTableScreen.class })
public class MixinPerspectiveCallers {
    @WrapWithCondition(method = "*", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/glu/Project;gluPerspective(FFFF)V"))
    private boolean capturePerspective(float fovY, float aspect, float near, float far) {
        return Capturer.onPerspective(fovY, aspect, near, far);
    }
}
