package net.caffeinemc.mods.sodium.client.model.light;

import net.minecraft.util.math.Direction;

public class CardinalLighting {
    private static final float[] BY_FACE = new float[] { 0.5f, 1.0f, 0.8f, 0.8f, 0.6f, 0.6f };

    public static float byFace(Direction face) {
        return BY_FACE[face.ordinal()];
    }
}
