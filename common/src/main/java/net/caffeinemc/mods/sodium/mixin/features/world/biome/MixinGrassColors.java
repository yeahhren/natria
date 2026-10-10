package net.caffeinemc.mods.sodium.mixin.features.world.biome;

import net.minecraft.client.world.color.GrassColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GrassColors.class)
public interface MixinGrassColors {
    @Accessor("colors")
    static int[] sodium$getColors() {
        throw new AssertionError();
    }
}
