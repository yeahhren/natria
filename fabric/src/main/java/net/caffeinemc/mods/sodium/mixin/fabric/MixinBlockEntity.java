package net.caffeinemc.mods.sodium.mixin.fabric;

import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockEntity.class)
public abstract class MixinBlockEntity implements RenderDataBlockEntity {
}
