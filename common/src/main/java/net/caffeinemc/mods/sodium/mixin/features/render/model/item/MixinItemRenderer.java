package net.caffeinemc.mods.sodium.mixin.features.render.model.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.immediate.BufferRenderer;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ItemRenderer.class)
public class MixinItemRenderer {
    @Unique
    private boolean sodium$captureGlint;

    @Unique
    private boolean sodium$glintRetained;

    @Unique
    private ItemStack sodium$tintStack;

    @Unique
    private int sodium$tintIndex;

    @Unique
    private int sodium$tintColor;

    @WrapOperation(method = "renderEnchantmentGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemRenderer;render(Lnet/minecraft/client/render/model/block/BakedModel;I)V", ordinal = 0))
    private void captureFirstGlintPass(ItemRenderer renderer, BakedModel model, int color, Operation<Void> original) {
        this.sodium$captureGlint = true;

        try {
            original.call(renderer, model, color);
        } finally {
            this.sodium$captureGlint = false;
        }
    }

    @WrapOperation(method = "renderEnchantmentGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemRenderer;render(Lnet/minecraft/client/render/model/block/BakedModel;I)V", ordinal = 1))
    private void replaySecondGlintPass(ItemRenderer renderer, BakedModel model, int color, Operation<Void> original) {
        if (!this.sodium$glintRetained) {
            original.call(renderer, model, color);
            return;
        }

        this.sodium$glintRetained = false;

        BufferBuilder buffer = Tesselator.getInstance().getBuffer();
        BufferRenderer.draw(buffer);
        buffer.clear();
    }

    @WrapOperation(method = "render(Lnet/minecraft/client/render/model/block/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/vertex/Tesselator;end()V"))
    private void retainGlintGeometry(Tesselator tesselator, Operation<Void> original) {
        if (!this.sodium$captureGlint) {
            original.call(tesselator);
            return;
        }

        BufferBuilder buffer = tesselator.getBuffer();
        buffer.end();
        BufferRenderer.draw(buffer);
        this.sodium$glintRetained = true;
    }

    @Inject(method = "renderQuads", at = @At("HEAD"))
    private void resetTintCache(BufferBuilder bufferBuilder, List<BakedQuad> quads, int color, ItemStack item, CallbackInfo ci) {
        this.sodium$tintStack = null;
    }

    @WrapOperation(method = "renderQuads", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;getColorTint(Lnet/minecraft/item/ItemStack;I)I"))
    private int cacheTintColor(Item instance, ItemStack stack, int tintIndex, Operation<Integer> original) {
        if (this.sodium$tintStack == stack && this.sodium$tintIndex == tintIndex) {
            return this.sodium$tintColor;
        }

        int color = original.call(instance, stack, tintIndex);

        this.sodium$tintStack = stack;
        this.sodium$tintIndex = tintIndex;
        this.sodium$tintColor = color;

        return color;
    }
}
