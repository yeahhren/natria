package net.caffeinemc.mods.sodium.mixin.features.render.entity.cull;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.entity.EntityOcclusion;
import net.minecraft.client.render.Culler;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer<T extends Entity> {
    @WrapMethod(
            method = "shouldRender")
    private boolean preShouldRender(T entity, Culler culler, double camX, double camY, double camZ, Operation<Boolean> original) {
        var renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer == null) {
            return original.call(entity, culler, camX, camY, camZ);
        }

        return renderer.isEntityVisible(entity) && original.call(entity, culler, camX, camY, camZ) && !EntityOcclusion.isOccluded(entity, camX, camY, camZ);
    }
}
