package net.caffeinemc.mods.sodium.mixin.fabric;

import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(WorldView.class)
public interface MixinWorldView extends FabricBlockGetter {
}
