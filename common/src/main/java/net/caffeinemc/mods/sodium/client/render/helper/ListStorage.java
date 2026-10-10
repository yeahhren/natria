package net.caffeinemc.mods.sodium.client.render.helper;

import net.minecraft.client.render.model.block.BakedModel;

import java.util.List;

public interface ListStorage {
    List<BakedModel> clearAndGet();
}
