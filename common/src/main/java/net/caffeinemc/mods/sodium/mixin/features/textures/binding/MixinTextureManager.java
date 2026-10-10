package net.caffeinemc.mods.sodium.mixin.features.textures.binding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.texture.Texture;
import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.resource.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(TextureManager.class)
public class MixinTextureManager {
    @Unique
    private Object sodium$lastLocation;

    @Unique
    private Object sodium$lastTexture;

    @WrapOperation(method = { "bind", "get" }, at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object lookupByIdentity(Map<Object, Object> textures, Object location, Operation<Object> original) {
        if (location == this.sodium$lastLocation && location != null) {
            return this.sodium$lastTexture;
        }

        Object texture = original.call(textures, location);

        if (texture != null) {
            this.sodium$lastLocation = location;
            this.sodium$lastTexture = texture;
        }

        return texture;
    }

    @Inject(method = "register(Lnet/minecraft/resource/Identifier;Lnet/minecraft/client/render/texture/Texture;)Z", at = @At("HEAD"))
    private void invalidateOnRegister(Identifier location, Texture texture, CallbackInfoReturnable<Boolean> cir) {
        this.sodium$lastLocation = null;
        this.sodium$lastTexture = null;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void invalidateOnClose(Identifier location, CallbackInfo ci) {
        this.sodium$lastLocation = null;
        this.sodium$lastTexture = null;
    }
}
