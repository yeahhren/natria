package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.minecraft.client.render.ItemInHandRenderer;
import net.minecraft.client.render.block.entity.SignRenderer;
import net.minecraft.client.render.entity.ArrowRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.ItemFrameRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({ SignRenderer.class, ArrowRenderer.class, EntityRenderer.class, ItemFrameRenderer.class, LivingEntityRenderer.class, ItemInHandRenderer.class })
public class MixinNormalCallers {
    @WrapWithCondition(method = "*", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glNormal3f(FFF)V"))
    private boolean trackNormal(float x, float y, float z) {
        CaptureFixedFunction.setNormal(x, y, z);
        return true;
    }
}
