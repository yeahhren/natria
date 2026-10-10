package net.caffeinemc.mods.sodium.client.render.immediate.cache;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.NbtCompound;

import com.google.common.collect.MapMaker;

import java.util.Map;
import java.util.function.Function;

public class ProfileCache {
    private static final Map<NbtCompound, GameProfile> PROFILES = new MapMaker().weakKeys().makeMap();

    public static GameProfile get(NbtCompound compound, Function<NbtCompound, GameProfile> reader) {
        if (compound == null) {
            return reader.apply(null);
        }

        GameProfile profile = PROFILES.get(compound);

        if (profile == null) {
            profile = reader.apply(compound);

            if (profile != null) {
                PROFILES.put(compound, profile);
            }
        }

        return profile;
    }
}
