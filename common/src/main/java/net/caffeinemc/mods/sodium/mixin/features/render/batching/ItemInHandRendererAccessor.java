package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import net.minecraft.client.render.ItemInHandRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccessor {
    @Accessor("handHeight")
    float sodium$getHandHeight();

    @Accessor("lastHandHeight")
    float sodium$getLastHandHeight();

    @Accessor("itemInHand")
    ItemStack sodium$getItemInHand();
}
