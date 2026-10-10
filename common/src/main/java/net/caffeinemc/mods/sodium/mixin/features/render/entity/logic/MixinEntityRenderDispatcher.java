package net.caffeinemc.mods.sodium.mixin.features.render.entity.logic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.RendererCache;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityRenderDispatcher.class)
public class MixinEntityRenderDispatcher {
    @WrapMethod(method = "getRenderer(Lnet/minecraft/entity/Entity;)Lnet/minecraft/client/render/entity/EntityRenderer;")
    private EntityRenderer<?> cacheRenderer(Entity entity, Operation<EntityRenderer<?>> original) {
        if (entity instanceof ClientPlayerEntity) {
            return original.call(entity);
        }

        RendererCache cache = (RendererCache) entity;
        EntityRenderer<?> renderer = cache.sodium$getRenderer(this);

        if (renderer == null) {
            renderer = original.call(entity);
            cache.sodium$setRenderer(this, renderer);
        }

        return renderer;
    }
}
