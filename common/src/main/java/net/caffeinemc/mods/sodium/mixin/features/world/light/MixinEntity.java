package net.caffeinemc.mods.sodium.mixin.features.world.light;

import net.caffeinemc.mods.sodium.client.world.RenderLightCache;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Entity.class)
public abstract class MixinEntity {
    @Shadow
    public World world;

    @Shadow
    public double x;

    @Shadow
    public double y;

    @Shadow
    public double z;

    @Shadow
    public abstract float getEyeHeight();

    @Overwrite
    public int getLightLevel(float tickDelta) {
        int x = MathHelper.floor(this.x);
        int y = MathHelper.floor(this.y + (double) this.getEyeHeight());
        int z = MathHelper.floor(this.z);

        if (this.world.isClient && RenderLightCache.isActive()) {
            return RenderLightCache.entityLightLevel(this.world, x, y, z);
        }

        BlockPos pos = new BlockPos(x, y, z);

        return this.world.isChunkLoaded(pos) ? this.world.getLightColor(pos, 0) : 0;
    }

    @Overwrite
    public float getBrightness(float tickDelta) {
        int x = MathHelper.floor(this.x);
        int y = MathHelper.floor(this.y + (double) this.getEyeHeight());
        int z = MathHelper.floor(this.z);

        if (this.world.isClient && RenderLightCache.isActive()) {
            return RenderLightCache.entityBrightness(this.world, x, y, z);
        }

        BlockPos pos = new BlockPos(x, y, z);

        return this.world.isChunkLoaded(pos) ? this.world.getBrightness(pos) : 0.0F;
    }
}
