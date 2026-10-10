package net.caffeinemc.mods.sodium.mixin.features.render.entity.logic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientPlayerEntity.class)
public class MixinClientPlayerEntity {
    @Unique
    private int sodium$spectatorTick = Integer.MIN_VALUE;

    @Unique
    private boolean sodium$spectator;

    @WrapMethod(method = "isSpectator")
    private boolean cacheSpectator(Operation<Boolean> original) {
        int tick = ((ClientPlayerEntity) (Object) this).ticks;

        if (tick != this.sodium$spectatorTick) {
            this.sodium$spectator = original.call();
            this.sodium$spectatorTick = tick;
        }

        return this.sodium$spectator;
    }
}
