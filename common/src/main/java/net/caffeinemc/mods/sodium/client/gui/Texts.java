package net.caffeinemc.mods.sodium.client.gui;

import net.minecraft.text.Formatting;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

public class Texts {
    public static Text withStyle(Text text, Formatting... formattings) {
        Style style = text.getStyle().copy();

        for (Formatting formatting : formattings) {
            switch (formatting) {
                case BOLD -> style.setBold(true);
                case ITALIC -> style.setItalic(true);
                case UNDERLINE -> style.setUnderlined(true);
                case STRIKETHROUGH -> style.setStrikethrough(true);
                case OBFUSCATED -> style.setObfuscated(true);
                case RESET -> style = new Style();
                default -> style.setColor(formatting);
            }
        }

        return text.setStyle(style);
    }

    private static final Formatting[] COLORS = {
            Formatting.BLACK, Formatting.DARK_BLUE, Formatting.DARK_GREEN, Formatting.DARK_AQUA,
            Formatting.DARK_RED, Formatting.DARK_PURPLE, Formatting.GOLD, Formatting.GRAY,
            Formatting.DARK_GRAY, Formatting.BLUE, Formatting.GREEN, Formatting.AQUA,
            Formatting.RED, Formatting.LIGHT_PURPLE, Formatting.YELLOW, Formatting.WHITE
    };

    public static Formatting nearestColor(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        Formatting nearest = Formatting.WHITE;
        int nearestDistance = Integer.MAX_VALUE;

        for (int i = 0; i < COLORS.length; i++) {
            int base = (i >> 3 & 1) * 85;
            int cr = (i >> 2 & 1) * 170 + base;
            int cg = (i >> 1 & 1) * 170 + base;
            int cb = (i & 1) * 170 + base;

            if (i == 6) {
                cg = 170;
                cr = 255;
            }

            int distance = (r - cr) * (r - cr) + (g - cg) * (g - cg) + (b - cb) * (b - cb);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = COLORS[i];
            }
        }

        return nearest;
    }

    public static Text withColor(Text text, int rgb) {
        return withStyle(text, nearestColor(rgb));
    }

    public static int width(net.minecraft.client.render.TextRenderer font, Text text) {
        return font.getWidth(text.getFormattedString());
    }
}
