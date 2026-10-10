package net.caffeinemc.mods.sodium.mixin.core;

import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GLX;init()V", shift = At.Shift.AFTER))
    private void onContextInitialized(CallbackInfo ci) {
        RenderSystem.initialize();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void postInit(CallbackInfo ci) {
        ConfigManager.registerConfigsLate();
    }
}
