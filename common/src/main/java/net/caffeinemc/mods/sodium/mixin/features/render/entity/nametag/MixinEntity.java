package net.caffeinemc.mods.sodium.mixin.features.render.entity.nametag;

import net.caffeinemc.mods.sodium.client.render.immediate.cache.DisplayNameCache;
import net.caffeinemc.mods.sodium.client.render.immediate.cache.RendererCache;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// display names seem to be eating some framerate
@Mixin(Entity.class)
public class MixinEntity implements DisplayNameCache, RendererCache {
    @Unique
    private Object sodium$rendererOwner;

    @Unique
    private EntityRenderer<?> sodium$renderer;

    @Override
    public EntityRenderer<?> sodium$getRenderer(Object dispatcher) {
        return this.sodium$rendererOwner == dispatcher ? this.sodium$renderer : null;
    }

    @Override
    public void sodium$setRenderer(Object dispatcher, EntityRenderer<?> renderer) {
        this.sodium$rendererOwner = dispatcher;
        this.sodium$renderer = renderer;
    }

    @Unique
    private int sodium$nameTick = Integer.MIN_VALUE;

    @Unique
    private Text sodium$name;

    @Unique
    private String sodium$formattedName;

    @Override
    public Text sodium$getCachedDisplayName(int tick) {
        return this.sodium$nameTick == tick ? this.sodium$name : null;
    }

    @Override
    public void sodium$setCachedDisplayName(int tick, Text text) {
        this.sodium$nameTick = tick;
        this.sodium$name = text;
        this.sodium$formattedName = null;
    }

    @Override
    public String sodium$getCachedFormattedName(Text text) {
        if (text != this.sodium$name) {
            return null;
        }

        String formatted = this.sodium$formattedName;

        if (formatted == null) {
            formatted = text.getFormattedString();
            this.sodium$formattedName = formatted;
        }

        return formatted;
    }
}
