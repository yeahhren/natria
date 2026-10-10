package net.caffeinemc.mods.sodium.mixin.frapi;

import net.caffeinemc.mods.sodium.client.render.frapi.ModelOverrides;
import net.caffeinemc.mods.sodium.client.render.immediate.atlas.ItemSpriteAtlas;
import net.caffeinemc.mods.sodium.client.render.frapi.render.ItemRenderContext;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class MixinItemRenderer {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void registerDynamicModels(CallbackInfo ci) {
        ItemSpriteAtlas.setDynamicModels(ModelOverrides::overridesItemQuads);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/model/block/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void onRenderModel(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        if (ModelOverrides.overridesItemQuads(model)) {
            ItemRenderContext.render(model, color, stack);
            ci.cancel();
        }
    }
}
