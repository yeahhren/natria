package net.caffeinemc.mods.sodium.mixin.features.render.block_entity.skull;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.render.block.entity.SkullRenderer;
import net.minecraft.client.resource.skin.SkinManager;
import net.minecraft.resource.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.WeakHashMap;

@Mixin(SkullRenderer.class)
public class MixinSkullRenderer {
    @Unique
    private final Map<MinecraftProfileTexture, Identifier> sodium$skins = new WeakHashMap<>();

    @WrapOperation(method = "render(FFFLnet/minecraft/util/math/Direction;FILcom/mojang/authlib/GameProfile;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resource/skin/SkinManager;register(Lcom/mojang/authlib/minecraft/MinecraftProfileTexture;Lcom/mojang/authlib/minecraft/MinecraftProfileTexture$Type;)Lnet/minecraft/resource/Identifier;"))
    private Identifier cacheSkin(SkinManager manager, MinecraftProfileTexture texture, MinecraftProfileTexture.Type type, Operation<Identifier> original) {
        Identifier identifier = this.sodium$skins.get(texture);

        if (identifier == null) {
            identifier = original.call(manager, texture, type);
            this.sodium$skins.put(texture, identifier);
        }

        return identifier;
    }
}
