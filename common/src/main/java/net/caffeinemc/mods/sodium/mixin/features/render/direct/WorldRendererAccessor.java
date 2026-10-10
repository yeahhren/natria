package net.caffeinemc.mods.sodium.mixin.features.render.direct;

import net.minecraft.client.render.world.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WorldRenderer.class)
public interface WorldRendererAccessor {
    @Invoker("shouldRenderEntityOutlines")
    boolean sodium$shouldRenderEntityOutlines();
}
