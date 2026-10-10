package net.caffeinemc.mods.sodium.mixin.features.render.block_entity.chest;

import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.chest.ChestSprites;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.resource.manager.ResourceManager;
import net.minecraft.client.texture.SpriteSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(TextureAtlas.class)
public class MixinTextureAtlas {
    @Shadow
    @Final
    private Map<String, TextureAtlasSprite> sourcedSprites;

    @Inject(method = "load(Lnet/minecraft/client/resource/manager/ResourceManager;Lnet/minecraft/client/texture/SpriteSource;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/SpriteSource;registerSprites(Lnet/minecraft/client/render/texture/TextureAtlas;)V", shift = At.Shift.AFTER))
    private void registerChestSprites(ResourceManager resourceManager, SpriteSource spriteSource, CallbackInfo ci) {
        ChestSprites.register(this.sourcedSprites);
    }

    @Inject(method = "loadAndStitch", at = @At("RETURN"))
    private void resolveChestSprites(ResourceManager resourceManager, CallbackInfo ci) {
        ChestSprites.resolve((TextureAtlas) (Object) this);
    }
}
