package net.caffeinemc.mods.sodium.client.render.immediate.cache;

import net.minecraft.client.render.entity.EntityRenderer;

public interface RendererCache {
    EntityRenderer<?> sodium$getRenderer(Object dispatcher);

    void sodium$setRenderer(Object dispatcher, EntityRenderer<?> renderer);
}
