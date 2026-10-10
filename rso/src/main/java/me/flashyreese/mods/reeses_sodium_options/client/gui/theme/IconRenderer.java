package me.flashyreese.mods.reeses_sodium_options.client.gui.theme;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.minecraft.resource.Identifier;

public final class IconRenderer {
    public static int renderIconWithSpacing(GuiGraphicsExtractor guiGraphics, Identifier icon, int color, boolean monochrome, int x, int y, int height, int spacing) {
        int iconSize = height - spacing * 2;
        int iconX = x + spacing;
        int iconY = y + height / 2 - iconSize / 2;

        if (monochrome) {
            guiGraphics.blit(icon, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 1, 1, 1, 1, color);
        } else {
            guiGraphics.blit(icon, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 1, 1, 1, 1);
        }

        return spacing * 2 + iconSize;
    }
}
