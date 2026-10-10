package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.GlStateRecord;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureMatrices;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.render.ItemInHandRenderer;
import net.minecraft.item.ItemStack;
import net.caffeinemc.mods.sodium.client.render.immediate.atlas.ItemSpriteAtlas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.Window;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.FloatBuffer;
import java.util.Arrays;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {
    @Unique
    private boolean sodium$guiRegion;

    @Inject(method = "render(FJ)V", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GameGui;render(F)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(IIF)V")
    })
    private void beginGuiRegion(float tickDelta, long startTime, CallbackInfo ci) {
        if (!this.sodium$guiRegion && SodiumClientMod.options().performance.batchGuiRendering) {
            this.sodium$guiRegion = Capturer.beginRegion();

            if (this.sodium$guiRegion) {
                ItemSpriteAtlas.beginFrame(new Window(Minecraft.getInstance()).getScale());
            }
        }
    }

    @Inject(method = "render(FJ)V", at = @At("RETURN"))
    private void endGuiRegion(float tickDelta, long startTime, CallbackInfo ci) {
        if (this.sodium$guiRegion) {
            this.sodium$guiRegion = false;
            ItemSpriteAtlas.beginFrame(0);
            Capturer.endRegion();
        }
    }

    @Unique
    private GlStateRecord sodium$handState;

    @Unique
    private int sodium$handTicks;

    @Unique
    private int sodium$handSlot;

    @Unique
    private ItemStack sodium$handStack;

    @Unique
    private int sodium$handWidth;

    @Unique
    private int sodium$handHeight;

    @Unique
    private final float[] sodium$pose = new float[40];

    @Unique
    private final float[] sodium$recordedPose = new float[40];

    @Unique
    private boolean sodium$capturePose(ItemInHandRenderer renderer, Minecraft minecraft, float tickDelta) {
        LocalClientPlayerEntity player = minecraft.player;

        if (player.getItemUseTimer() > 0) {
            return false;
        }

        ItemInHandRendererAccessor accessor = (ItemInHandRendererAccessor) renderer;
        float[] pose = this.sodium$pose;

        CaptureMatrices.MODELVIEW.top().get(pose, 0);
        CaptureMatrices.PROJECTION.top().get(pose, 16);

        float lastHeight = accessor.sodium$getLastHandHeight();
        pose[32] = lastHeight + (accessor.sodium$getHandHeight() - lastHeight) * tickDelta;
        pose[33] = player.getAttackAnimationProgress(tickDelta);
        pose[34] = player.lastPitch + (player.pitch - player.lastPitch) * tickDelta;
        pose[35] = player.lastYaw + (player.yaw - player.lastYaw) * tickDelta;
        pose[36] = player.lastEasedPitch + (player.easedPitch - player.lastEasedPitch) * tickDelta;
        pose[37] = player.lastEasedYaw + (player.easedYaw - player.lastEasedYaw) * tickDelta;
        pose[38] = player.isInvisible() ? 1.0F : 0.0F;
        pose[39] = System.identityHashCode(accessor.sodium$getItemInHand());

        return true;
    }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/ItemInHandRenderer;renderInFirstPerson(F)V"))
    private void renderHandBatched(ItemInHandRenderer renderer, float tickDelta, Operation<Void> original) {
        var options = SodiumClientMod.options().performance;

        if (!options.batchEntityRendering || !Capturer.beginRegion(true)) {
            original.call(renderer, tickDelta);
            return;
        }

        try {
            Minecraft minecraft = Minecraft.getInstance();

            if (!options.retainedHud || minecraft.player == null) {
                original.call(renderer, tickDelta);
                return;
            }

            ItemStack stack = minecraft.player.inventory.getSelectedItem();
            int ticks = minecraft.player.ticks;
            int slot = minecraft.player.inventory.selectedSlot;

            boolean posed = this.sodium$capturePose(renderer, minecraft, tickDelta);

            boolean replayable = posed
                    && this.sodium$handState != null
                    && Capturer.HAND.isValid()
                    && this.sodium$handTicks == ticks
                    && this.sodium$handSlot == slot
                    && this.sodium$handStack == stack
                    && this.sodium$handWidth == minecraft.width
                    && this.sodium$handHeight == minecraft.height
                    && Arrays.equals(this.sodium$pose, this.sodium$recordedPose);

            if (replayable && Capturer.replayRetained(Capturer.HAND)) {
                this.sodium$handState.apply();
                return;
            }

            boolean recording = Capturer.beginRetained(Capturer.HAND);
            original.call(renderer, tickDelta);

            if (recording && Capturer.endRetained()) {
                if (this.sodium$handState == null) {
                    this.sodium$handState = new GlStateRecord();
                }

                this.sodium$handState.capture();
                System.arraycopy(this.sodium$pose, 0, this.sodium$recordedPose, 0, this.sodium$pose.length);

                if (!posed) {
                    this.sodium$recordedPose[0] = Float.NaN;
                }

                this.sodium$handTicks = ticks;
                this.sodium$handSlot = slot;
                this.sodium$handStack = stack;
                this.sodium$handWidth = minecraft.width;
                this.sodium$handHeight = minecraft.height;
            }
        } finally {
            Capturer.endRegion();
        }
    }

    @WrapWithCondition(method = "setupFog", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glFog(ILjava/nio/FloatBuffer;)V"))
    private boolean trackFogColor(int name, FloatBuffer value) {
        if (name == 2918) {
            CaptureFixedFunction.setFogColor(value);
        }

        return true;
    }

    @WrapWithCondition(method = "renderAxisIndicators", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glLineWidth(F)V"))
    private boolean trackLineWidth(float width) {
        CaptureFixedFunction.lineWidth = width;
        return true;
    }
}
