package net.caffeinemc.mods.sodium.mixin.fabric;

import net.minecraft.client.render.block.BlockRenderDispatcher;
import net.minecraft.client.render.block.LiquidRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockRenderDispatcher.class)
public interface MixinBlockRenderDispatcher {
    @Accessor("liquidRenderer")
    LiquidRenderer sodium$getLiquidRenderer();
}
