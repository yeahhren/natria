package net.caffeinemc.mods.sodium.mixin.core.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.model.SodiumQuadAtlas;
import net.caffeinemc.mods.sodium.client.render.texture.ExtendedTextureAtlas;
import net.caffeinemc.mods.sodium.client.render.texture.SodiumSpriteFinder;
import net.caffeinemc.mods.sodium.client.render.texture.SodiumSpriteFinderImpl;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteFinderCache;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.texture.TextureUtil;
import net.minecraft.client.resource.manager.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(TextureAtlas.class)
public class MixinTextureAtlas implements ExtendedTextureAtlas {
    @Shadow
    @Final
    private Map<String, TextureAtlasSprite> stitchedSprites;

    @Shadow
    @Final
    private TextureAtlasSprite missingSprite;

    @Unique
    private int width;

    @Unique
    private int height;

    @WrapOperation(method = "loadAndStitch", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/texture/TextureUtil;prepare(IIII)V"))
    private void sodium$captureAtlasSize(int glId, int maxMipLevel, int width, int height, Operation<Void> original) {
        this.width = width;
        this.height = height;

        original.call(glId, maxMipLevel, width, height);
    }

    @Inject(method = "loadAndStitch", at = @At("RETURN"))
    private void sodium$deleteSpriteFinder(ResourceManager resourceManager, CallbackInfo ci) {
        SpriteFinderCache.resetSpriteFinder();
    }

    @Override
    public SodiumSpriteFinder sodium$getSpriteFinder() {
        return new SodiumSpriteFinderImpl(this.stitchedSprites, this.missingSprite, SodiumQuadAtlas.BLOCK);
    }

    @Override
    public int sodium$getWidth() {
        return this.width;
    }

    @Override
    public int sodium$getHeight() {
        return this.height;
    }
}
