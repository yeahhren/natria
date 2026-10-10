package net.caffeinemc.mods.sodium.mixin.core.render;

import net.caffeinemc.mods.sodium.api.vertex.format.VertexFormatExtensions;
import net.caffeinemc.mods.sodium.api.vertex.format.VertexFormatRegistry;
import net.minecraft.client.render.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VertexFormat.class)
public class MixinVertexFormat implements VertexFormatExtensions {
    @Unique
    private int sodium$globalId;

    @Inject(method = "<init>()V", at = @At("RETURN"))
    private void afterInit(CallbackInfo ci) {
        this.sodium$globalId = VertexFormatRegistry.instance()
                .allocateGlobalId((VertexFormat) (Object) this);
    }

    @Inject(method = "<init>(Lnet/minecraft/client/render/vertex/VertexFormat;)V", at = @At("RETURN"))
    private void afterCopy(VertexFormat format, CallbackInfo ci) {
        this.sodium$globalId = VertexFormatRegistry.instance()
                .allocateGlobalId((VertexFormat) (Object) this);
    }

    @Override
    public int sodium$getGlobalId() {
        return this.sodium$globalId;
    }
}
