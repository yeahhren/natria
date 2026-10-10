package net.caffeinemc.mods.sodium.mixin.features.render.entity.nametag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.DisplayNameCache;
import net.caffeinemc.mods.sodium.client.render.immediate.nametag.NameTagRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @WrapMethod(method = "renderNameTag(Lnet/minecraft/entity/living/LivingEntity;DDD)V")
    private void deferNameTag(LivingEntity entity, double dx, double dy, double dz, Operation<Void> original) {
        Capturer.pushDeferred();

        try {
            original.call(entity, dx, dy, dz);
        } finally {
            Capturer.popDeferred();
        }
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/entity/living/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GlStateManager;pushMatrix()V"), cancellable = true)
    private void renderSneakingNameTagDirect(LivingEntity entity, double dx, double dy, double dz, CallbackInfo ci, @Local String name) {
        if (!Capturer.isRegionActive()) {
            return;
        }

        EntityRenderer<?> renderer = (EntityRenderer<?>) (Object) this;
        EntityRenderDispatcher dispatcher = renderer.getDispatcher();
        float y = (float) dy + entity.height + 0.5F - (entity.isBaby() ? entity.height / 2.0F : 0.0F);

        if (NameTagRenderer.render(renderer.getTextRenderer(), name, (float) dx, y, (float) dz,
                dispatcher.cameraYaw, dispatcher.cameraPitch, 0.02666667F, 9.374999F, 0, true)) {
            ci.cancel();
        }
    }

    @Unique
    private LivingEntity sodium$nameEntity;

    @WrapOperation(method = "renderNameTag(Lnet/minecraft/entity/living/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/LivingEntity;getDisplayName()Lnet/minecraft/text/Text;"))
    private Text cacheDisplayName(LivingEntity entity, Operation<Text> original) {
        DisplayNameCache cache = (DisplayNameCache) entity;
        Text text = cache.sodium$getCachedDisplayName(entity.ticks);

        if (text == null) {
            text = original.call(entity);
            cache.sodium$setCachedDisplayName(entity.ticks, text);
        }

        this.sodium$nameEntity = entity;

        return text;
    }

    @WrapOperation(method = "renderNameTag(Lnet/minecraft/entity/living/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;getFormattedString()Ljava/lang/String;"))
    private String cacheFormattedName(Text text, Operation<String> original) {
        LivingEntity entity = this.sodium$nameEntity;
        this.sodium$nameEntity = null;

        if (entity != null) {
            String formatted = ((DisplayNameCache) entity).sodium$getCachedFormattedName(text);

            if (formatted != null) {
                return formatted;
            }
        }

        return original.call(text);
    }
}
