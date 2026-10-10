package net.caffeinemc.mods.sodium.mixin.features.render.gui.item_atlas;

import net.caffeinemc.mods.sodium.client.render.immediate.atlas.ItemSpriteAtlas;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.item.ItemModelShaper;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.client.resource.manager.ResourceManager;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {
    @Shadow
    @Final
    private ItemModelShaper modelShaper;

    @Shadow
    @Final
    private TextureManager textureManager;

    @Shadow
    public float zOffset;

    @Shadow
    public abstract void renderGuiItemModel(ItemStack item, int x, int y);

    @Unique
    private boolean sodium$rasterizing;

    @Inject(method = "renderGuiItemModel", at = @At("HEAD"), cancellable = true)
    private void renderFromAtlas(ItemStack item, int x, int y, CallbackInfo ci) {
        if (this.sodium$rasterizing) {
            return;
        }

        BakedModel model = this.modelShaper.getModel(item);

        if (model == null || !ItemSpriteAtlas.canUse(item, model)) {
            return;
        }

        boolean drawn = ItemSpriteAtlas.draw(item, model, x, y, this.zOffset, () -> {
            this.sodium$rasterizing = true;

            try {
                this.renderGuiItemModel(item, ItemSpriteAtlas.PADDING, ItemSpriteAtlas.PADDING);
            } finally {
                this.sodium$rasterizing = false;
            }
        });

        if (!drawn) {
            return;
        }

        this.textureManager.bind(TextureAtlas.BLOCKS_LOCATION);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableAlphaTest();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableLighting();

        ci.cancel();
    }

    @Inject(method = "reload", at = @At("RETURN"))
    private void clearAtlas(ResourceManager resourceManager, CallbackInfo ci) {
        ItemSpriteAtlas.clear();
    }
}
