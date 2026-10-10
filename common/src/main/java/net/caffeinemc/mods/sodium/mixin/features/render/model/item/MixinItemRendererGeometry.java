package net.caffeinemc.mods.sodium.mixin.features.render.model.item;

import net.caffeinemc.mods.sodium.client.render.immediate.ItemMeshIdentifier;
import net.caffeinemc.mods.sodium.client.render.immediate.atlas.ItemSpriteAtlas;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(ItemRenderer.class)
public class MixinItemRendererGeometry {
    @Unique
    private static final Map<BakedModel, Map<ItemMeshIdentifier, CuboidGeometry>> sodium$geometry = new WeakHashMap<>();

    @Unique
    private ItemMeshIdentifier sodium$pending;

    @Unique
    private BakedModel sodium$pendingModel;

    @Inject(method = "render(Lnet/minecraft/client/render/model/block/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void replayGeometry(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        if (this.sodium$pending != null || !Capturer.isRegionActive() || ItemSpriteAtlas.isDynamic(model)) {
            return;
        }

        int[] tints;

        if (color == -1 && stack != null) {
            int[] indices = ItemSpriteAtlas.modelTintIndices(model);
            tints = new int[indices.length];

            for (int i = 0; i < indices.length; i++) {
                tints[i] = stack.getItem().getColorTint(stack, indices[i]);
            }
        } else {
            tints = new int[0];
        }

        ItemMeshIdentifier key = new ItemMeshIdentifier(color, tints, GameRenderer.anaglyphEnabled);
        Map<ItemMeshIdentifier, CuboidGeometry> variants = sodium$geometry.get(model);
        CuboidGeometry geometry = variants != null ? variants.get(key) : null;

        if (geometry != null) {
            if (Capturer.tryModelPart(geometry)) {
                ci.cancel();
            }

            return;
        }

        this.sodium$pending = key;
        this.sodium$pendingModel = model;
        Capturer.beginRecording();
    }

    @Inject(method = "render(Lnet/minecraft/client/render/model/block/BakedModel;ILnet/minecraft/item/ItemStack;)V", at = @At("RETURN"))
    private void storeGeometry(BakedModel model, int color, ItemStack stack, CallbackInfo ci) {
        ItemMeshIdentifier key = this.sodium$pending;

        if (key == null || this.sodium$pendingModel != model) {
            return;
        }

        this.sodium$pending = null;
        this.sodium$pendingModel = null;

        CuboidGeometry geometry = Capturer.endRecording();

        if (geometry != null) {
            Map<ItemMeshIdentifier, CuboidGeometry> variants = sodium$geometry.computeIfAbsent(model, m -> new HashMap<>());

            if (variants.size() < 64) {
                variants.put(key, geometry);
            }
        }
    }
}
