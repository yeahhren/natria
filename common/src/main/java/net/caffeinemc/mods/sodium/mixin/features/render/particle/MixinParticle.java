package net.caffeinemc.mods.sodium.mixin.features.render.particle;

import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.entity.particle.Particle;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Particle.class)
public abstract class MixinParticle extends Entity {
    @Shadow
    protected int spriteRow;

    @Shadow
    protected int spriteColumn;

    @Shadow
    protected float size;

    @Shadow
    protected float red;

    @Shadow
    protected float green;

    @Shadow
    protected float blue;

    @Shadow
    protected float alpha;

    @Shadow
    protected TextureAtlasSprite sprite;

    public MixinParticle(World world) {
        super(world);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void instanceParticle(BufferBuilder bufferBuilder, Entity camera, float tickDelta, float rotationX, float rotationZ, float rotationYZ,
                                  float rotationXY, float rotationXZ, CallbackInfo ci) {
        long pointer = Capturer.reserveParticle(rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ);

        if (pointer == 0L) {
            return;
        }

        float minU = this.spriteRow / 16.0F;
        float maxU = minU + 0.0624375F;
        float minV = this.spriteColumn / 16.0F;
        float maxV = minV + 0.0624375F;

        if (this.sprite != null) {
            minU = this.sprite.getUMin();
            maxU = this.sprite.getUMax();
            minV = this.sprite.getVMin();
            maxV = this.sprite.getVMax();
            SpriteUtil.INSTANCE.markSpriteActive(this.sprite);
        }

        float x = (float) (this.lastX + (this.x - this.lastX) * tickDelta - Particle.cameraX);
        float y = (float) (this.lastY + (this.y - this.lastY) * tickDelta - Particle.cameraY);
        float z = (float) (this.lastZ + (this.z - this.lastZ) * tickDelta - Particle.cameraZ);

        Capturer.writeParticle(pointer, x, y, z, 0.1F * this.size, minU, minV, maxU, maxV,
                this.red, this.green, this.blue, this.alpha, this.getLightLevel(tickDelta));

        ci.cancel();
    }
}
