package net.caffeinemc.mods.sodium.client.gui;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.text.Formatting;

import java.util.List;

public class SodiumDebugEntry {
    private static Formatting getVersionColor() {
        String version = SodiumClientMod.getVersion();
        Formatting color;

        if (version.contains("-local")) {
            color = Formatting.RED;
        } else if (version.contains("-snapshot")) {
            color = Formatting.LIGHT_PURPLE;
        } else {
            color = Formatting.GREEN;
        }

        return color;
    }

    public static void display(List<String> lines, boolean verbose) {
        lines.add("%sNatria Renderer (%s)".formatted(getVersionColor(), SodiumClientMod.getVersion()));

        var renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer != null) {
            lines.addAll(renderer.getDebugStrings(verbose));
        }
    }
}
