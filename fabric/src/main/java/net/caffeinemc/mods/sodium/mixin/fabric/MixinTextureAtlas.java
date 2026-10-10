package net.caffeinemc.mods.sodium.mixin.fabric;

import net.fabricmc.fabric.impl.client.rendering.fluid.FluidRenderingRegistryImpl;
import net.minecraft.client.texture.SpriteSource;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
public class MixinTextureAtlas {
    @Inject(method = "load(Lnet/minecraft/client/resource/manager/ResourceManager;Lnet/minecraft/client/texture/SpriteSource;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/SpriteSource;registerSprites(Lnet/minecraft/client/render/texture/TextureAtlas;)V", shift = At.Shift.AFTER))
    private void registerFluidSprites(ResourceManager resourceManager, SpriteSource spriteSource, CallbackInfo ci) {
        FluidRenderingRegistryImpl.registerTextures((TextureAtlas) (Object) this);
    }

    @Inject(method = "loadAndStitch", at = @At("RETURN"))
    private void bakeFluidSprites(ResourceManager resourceManager, CallbackInfo ci) {
        FluidRenderingRegistryImpl.bakeSprites((TextureAtlas) (Object) this);
    }
}
