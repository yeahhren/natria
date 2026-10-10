package net.caffeinemc.mods.sodium.mixin.frapi;

import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.client.render.model.block.BakedModel;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BakedModel.class)
public interface MixinBakedModel extends FabricBlockStateModel {
}
