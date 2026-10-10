package net.caffeinemc.mods.sodium.mixin.features.render.entity.cull;

import net.minecraft.client.render.FrustumData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FrustumData.class)
public class MixinFrustumData {
    @Shadow
    public float[][] frustum;

    @Inject(method = "contains", at = @At("HEAD"), cancellable = true)
    private void containsFast(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, CallbackInfoReturnable<Boolean> cir) {
        float[][] planes = this.frustum;

        for (int i = 0; i < 6; i++) {
            float[] plane = planes[i];
            float a = plane[0];
            float b = plane[1];
            float c = plane[2];

            double distance = a * (a > 0.0F ? maxX : minX) + b * (b > 0.0F ? maxY : minY) + c * (c > 0.0F ? maxZ : minZ) + plane[3];

            if (!(distance > 0.0)) {
                cir.setReturnValue(false);
                return;
            }
        }

        cir.setReturnValue(true);
    }
}
