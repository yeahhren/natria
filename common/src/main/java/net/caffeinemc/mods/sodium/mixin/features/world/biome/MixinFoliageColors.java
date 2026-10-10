package net.caffeinemc.mods.sodium.mixin.features.world.biome;

import net.minecraft.client.world.color.FoliageColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FoliageColors.class)
public interface MixinFoliageColors {
    @Accessor("colors")
    static int[] sodium$getColors() {
        throw new AssertionError();
    }
}
