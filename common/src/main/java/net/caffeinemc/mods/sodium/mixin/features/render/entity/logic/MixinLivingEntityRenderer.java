package net.caffeinemc.mods.sodium.mixin.features.render.entity.logic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.text.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {
    @Unique
    private String sodium$lastName;

    @Unique
    private String sodium$lastStripped;

    @WrapOperation(method = "applyRotation", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Formatting;strip(Ljava/lang/String;)Ljava/lang/String;"))
    private String cacheStrippedName(String name, Operation<String> original) {
        if (name != null && name == this.sodium$lastName) {
            return this.sodium$lastStripped;
        }

        String stripped = original.call(name);
        this.sodium$lastName = name;
        this.sodium$lastStripped = stripped;

        return stripped;
    }
}
