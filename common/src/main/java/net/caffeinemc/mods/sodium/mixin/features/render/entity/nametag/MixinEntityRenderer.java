package net.caffeinemc.mods.sodium.mixin.features.render.entity.nametag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.DisplayNameCache;
import net.caffeinemc.mods.sodium.client.render.immediate.nametag.NameTagRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
    @Shadow
    @Final
    protected EntityRenderDispatcher dispatcher;

    @Shadow
    public TextRenderer getTextRenderer() {
        throw new AssertionError();
    }

    @WrapMethod(method = "renderNameTag(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V")
    private void renderNameTagDirect(Entity entity, String name, double dx, double dy, double dz, int distance, Operation<Void> original) {
        if (Capturer.isRegionActive()) {
            if (entity.squaredDistanceTo(this.dispatcher.camera) > distance * distance) {
                return;
            }

            int offset = name.equals("deadmau5") ? -10 : 0;

            if (NameTagRenderer.render(this.getTextRenderer(), name, (float) dx, (float) dy + entity.height + 0.5F, (float) dz,
                    this.dispatcher.cameraYaw, this.dispatcher.cameraPitch, 0.016666668F * 1.6F, 0.0F, offset, false)) {
                return;
            }
        }

        Capturer.pushDeferred();

        try {
            original.call(entity, name, dx, dy, dz, distance);
        } finally {
            Capturer.popDeferred();
        }
    }

    @Unique
    private Entity sodium$nameEntity;

    @WrapOperation(method = "renderNameTag(Lnet/minecraft/entity/Entity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getDisplayName()Lnet/minecraft/text/Text;"))
    private Text cacheDisplayName(Entity entity, Operation<Text> original) {
        DisplayNameCache cache = (DisplayNameCache) entity;
        Text text = cache.sodium$getCachedDisplayName(entity.ticks);

        if (text == null) {
            text = original.call(entity);
            cache.sodium$setCachedDisplayName(entity.ticks, text);
        }

        this.sodium$nameEntity = entity;

        return text;
    }

    @WrapOperation(method = "renderNameTag(Lnet/minecraft/entity/Entity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;getFormattedString()Ljava/lang/String;"))
    private String cacheFormattedName(Text text, Operation<String> original) {
        Entity entity = this.sodium$nameEntity;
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
