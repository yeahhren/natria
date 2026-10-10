package net.caffeinemc.mods.sodium.mixin.features.render.immediate.quads;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.QuadRenderer;
import net.minecraft.client.render.vertex.BufferUploader;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BufferUploader.class)
public class MixinBufferUploader {
    @WrapWithCondition(method = "end", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glDrawArrays(III)V"))
    private boolean drawQuadsIndexed(int mode, int first, int count) {
        if (mode != GL11.GL_QUADS) {
            return true;
        }

        QuadRenderer.drawQuads(first, count);

        return false;
    }
}
