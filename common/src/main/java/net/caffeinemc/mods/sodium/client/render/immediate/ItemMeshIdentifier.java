package net.caffeinemc.mods.sodium.client.render.immediate;

import java.util.Arrays;

public class ItemMeshIdentifier {
    private final int color;
    private final int[] tints;
    private final boolean anaglyph;
    private final int hash;

    public ItemMeshIdentifier(int color, int[] tints, boolean anaglyph) {
        this.color = color;
        this.tints = tints;
        this.anaglyph = anaglyph;
        this.hash = (Arrays.hashCode(tints) * 31 + color) * 31 + (anaglyph ? 1 : 0);
    }

    @Override
    public int hashCode() {
        return this.hash;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ItemMeshIdentifier other && other.color == this.color && other.anaglyph == this.anaglyph && Arrays.equals(other.tints, this.tints);
    }
}
