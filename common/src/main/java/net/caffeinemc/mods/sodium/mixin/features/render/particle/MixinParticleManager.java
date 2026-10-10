package net.caffeinemc.mods.sodium.mixin.features.render.particle;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.ParticleManager;
import net.minecraft.client.entity.particle.Particle;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ParticleManager.class)
public class MixinParticleManager {
    @Unique
    private static final double PARTICLE_MARGIN = 1.0;

    @WrapWithCondition(method = { "render", "renderLit" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/particle/Particle;render(Lnet/minecraft/client/render/vertex/BufferBuilder;Lnet/minecraft/entity/Entity;FFFFFF)V"))
    private boolean cullParticle(Particle particle, BufferBuilder bufferBuilder, Entity camera, float tickDelta, float dx, float dy, float dz, float forwards, float sideways) {
        if (!SodiumClientMod.options().performance.useEntityCulling) {
            return true;
        }

        var renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer == null) {
            return true;
        }

        Box box = particle.getShape();

        return renderer.isBoxVisible(box.minX - PARTICLE_MARGIN, box.minY - PARTICLE_MARGIN, box.minZ - PARTICLE_MARGIN,
                box.maxX + PARTICLE_MARGIN, box.maxY + PARTICLE_MARGIN, box.maxZ + PARTICLE_MARGIN);
    }
}
