package net.caffeinemc.mods.sodium.mixin.features.render.entity.logic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.ProfileCache;
import net.minecraft.client.render.entity.BlockEntityItemRenderer;
import net.minecraft.client.render.entity.layer.WornSkullLayer;
import net.minecraft.nbt.NbtCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({ WornSkullLayer.class, BlockEntityItemRenderer.class })
public class MixinProfileReaders {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtUtils;readProfile(Lnet/minecraft/nbt/NbtCompound;)Lcom/mojang/authlib/GameProfile;"))
    private GameProfile cacheProfile(NbtCompound compound, Operation<GameProfile> original) {
        return ProfileCache.get(compound, original::call);
    }
}
