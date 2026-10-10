package net.caffeinemc.mods.sodium.mixin.features.textures.animations.tracking;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteContentsExtension;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.texture.TextureUtil;
import net.minecraft.client.resource.metadata.AnimationMetadata;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(TextureAtlasSprite.class)
public abstract class MixinTextureAtlasSprite implements SpriteContentsExtension {
    @Shadow
    private AnimationMetadata animation;

    @Shadow
    protected List<int[][]> frames;

    @Shadow
    protected int activeFrame;

    @Shadow
    protected int x;

    @Shadow
    protected int y;

    @Shadow
    protected int width;

    @Shadow
    protected int height;

    @Unique
    private boolean active;

    @Unique
    private boolean wasActiveThisTick;

    @Unique
    private boolean hasStaleFrame;

    @Override
    public void sodium$setActive(boolean value) {
        this.active = value;
    }

    @Override
    public boolean sodium$isActive() {
        return this.active;
    }

    @Override
    public boolean sodium$hasAnimation() {
        return this.animation != null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void captureActiveState(CallbackInfo ci) {
        this.wasActiveThisTick = this.active || !SodiumClientMod.options().performance.animateOnlyVisibleTextures;
        this.active = false;

        if (this.wasActiveThisTick && this.hasStaleFrame) {
            this.hasStaleFrame = false;

            int frame = this.animation.getFrameIndex(this.activeFrame);

            if (frame >= 0 && frame < this.frames.size()) {
                sodium$uploadFrame(this.frames.get(frame), this.width, this.height, this.x, this.y);
            }
        }
    }

    // on tile based deferred rendering GPUs, this function appears to be performing
    // pretty terribly, which I assume is because it modifies the texture filter & clamp
    // I dropped the two methods, but if something breaks we will need to do a bit more investigation
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/texture/TextureUtil;upload([[IIIIIZZ)V"))
    private boolean shouldUploadFrame(int[][] texture, int width, int height, int x, int y, boolean blur, boolean clamped) {
        if (this.sodium$shouldDraw()) {
            sodium$uploadFrame(texture, width, height, x, y);
        }

        return false;
    }

    @Unique
    private static void sodium$uploadFrame(int[][] texture, int width, int height, int x, int y) {
        for (int level = 0; level < texture.length; level++) {
            int[] pixels = texture[level];

            if (pixels == null) {
                continue;
            }

            GL11C.glTexSubImage2D(GL11C.GL_TEXTURE_2D, level, x >> level, y >> level, width >> level, height >> level, GL12C.GL_BGRA, GL12C.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        }
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/texture/TextureAtlasSprite;animatePrismarine()V"))
    private boolean shouldInterpolateFrame(TextureAtlasSprite sprite) {
        return this.sodium$shouldDraw();
    }

    @Unique
    private boolean sodium$shouldDraw() {
        if (this.wasActiveThisTick) {
            return true;
        }

        this.hasStaleFrame = true;
        return false;
    }
}
