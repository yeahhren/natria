package net.caffeinemc.mods.sodium.mixin.features.render.block_entity.chest;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderChestBlockEntity.class)
public abstract class MixinEnderChestBlockEntity extends BlockEntity {
    @Shadow
    public float animationProgress;

    @Shadow
    public float lastAnimationProgress;

    @Unique
    private boolean sodium$animating;

    @Inject(method = "tick", at = @At("RETURN"))
    private void onTick(CallbackInfo ci) {
        boolean animating = this.animationProgress != 0.0F || this.lastAnimationProgress != 0.0F;

        if (animating == this.sodium$animating) {
            return;
        }

        this.sodium$animating = animating;

        if (this.world == null || !this.world.isClient) {
            return;
        }

        SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer != null) {
            BlockPos pos = this.pos;
            renderer.scheduleRebuildForChunk(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4, true);
        }
    }
}
