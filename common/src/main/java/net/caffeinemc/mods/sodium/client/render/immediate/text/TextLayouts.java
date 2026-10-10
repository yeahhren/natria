package net.caffeinemc.mods.sodium.client.render.immediate.text;

public class TextLayouts {
    private static int generation;

    public static int generation() {
        return generation;
    }

    public static void invalidate() {
        generation++;
    }
}
