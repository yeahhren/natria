package net.caffeinemc.mods.sodium.mixin.features.render.block_entity.sign;

import net.caffeinemc.mods.sodium.client.render.immediate.cache.SignTextCache;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.SignTextCacheHolder;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SignBlockEntity.class)
public class MixinSignBlockEntity implements SignTextCacheHolder {
    @Shadow
    @Final
    public Text[] lines;

    @Unique
    private SignTextCache sodium$textCache;

    @Override
    public SignTextCache sodium$getTextCache() {
        if (this.sodium$textCache == null) {
            this.sodium$textCache = new SignTextCache(this.lines.length);
        }

        return this.sodium$textCache;
    }
}
