package net.caffeinemc.mods.sodium.client.render.immediate.cache;

import net.minecraft.text.Text;

public interface DisplayNameCache {
    Text sodium$getCachedDisplayName(int tick);

    void sodium$setCachedDisplayName(int tick, Text text);

    String sodium$getCachedFormattedName(Text text);
}
