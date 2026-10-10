package net.caffeinemc.mods.sodium.client.render.immediate.atlas;

import net.minecraft.client.render.model.block.BakedModel;

import java.util.Arrays;

public class ItemSpriteIdentifier {
    BakedModel model;
    int[] tints;
    int tintCount;
    int lighting;
    boolean anaglyph;
    private int hash;

    ItemSpriteIdentifier(int capacity) {
        this.tints = new int[capacity];
    }

    void set(BakedModel model, int tintCount, int lighting, boolean anaglyph) {
        this.model = model;
        this.tintCount = tintCount;
        this.lighting = lighting;
        this.anaglyph = anaglyph;

        int hash = System.identityHashCode(model);
        hash = hash * 31 + lighting;
        hash = hash * 31 + (anaglyph ? 1 : 0);

        for (int i = 0; i < tintCount; i++) {
            hash = hash * 31 + this.tints[i];
        }

        this.hash = hash;
    }

    void ensureCapacity(int count) {
        if (this.tints.length < count) {
            this.tints = Arrays.copyOf(this.tints, count);
        }
    }

    ItemSpriteIdentifier copy() {
        ItemSpriteIdentifier key = new ItemSpriteIdentifier(this.tintCount);
        System.arraycopy(this.tints, 0, key.tints, 0, this.tintCount);
        key.model = this.model;
        key.tintCount = this.tintCount;
        key.lighting = this.lighting;
        key.anaglyph = this.anaglyph;
        key.hash = this.hash;
        return key;
    }

    @Override
    public int hashCode() {
        return this.hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ItemSpriteIdentifier other)) {
            return false;
        }

        if (this.model != other.model || this.lighting != other.lighting || this.anaglyph != other.anaglyph || this.tintCount != other.tintCount) {
            return false;
        }

        for (int i = 0; i < this.tintCount; i++) {
            if (this.tints[i] != other.tints[i]) {
                return false;
            }
        }

        return true;
    }
}
