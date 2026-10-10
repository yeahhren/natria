package net.caffeinemc.mods.sodium.mixin.features.render.model;

import net.caffeinemc.mods.sodium.client.render.immediate.model.ImprovedItemModelBuilderBase;
import net.minecraft.client.render.model.block.ItemModelGenerator;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.resource.model.BlockElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemModelGenerator.class)
public class MixinItemModelGenerator {
    @Inject(method = "addSideElements", at = @At("HEAD"), cancellable = true)
    private void improvedBakeSideFaces(TextureAtlasSprite blockSprite, String key, int layer, CallbackInfoReturnable<List<BlockElement>> cir) {
        cir.setReturnValue(ImprovedItemModelBuilderBase.buildSideElements(blockSprite, key, layer));
    }
}
