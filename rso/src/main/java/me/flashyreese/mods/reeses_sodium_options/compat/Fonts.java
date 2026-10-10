package me.flashyreese.mods.reeses_sodium_options.compat;

import net.minecraft.client.render.TextRenderer;
import net.minecraft.text.Text;

import java.util.List;

public class Fonts {
    public static int width(TextRenderer font, String text) {
        return font.getWidth(text);
    }

    public static int width(TextRenderer font, Text text) {
        return font.getWidth(text.getFormattedString());
    }

    public static List<String> split(TextRenderer font, String text, int width) {
        return font.split(text, Math.max(1, width));
    }

    public static List<String> split(TextRenderer font, Text text, int width) {
        return split(font, text.getFormattedString(), width);
    }

    public static String trim(TextRenderer font, String text, int width) {
        return font.trim(text, Math.max(0, width));
    }

    public static String trim(TextRenderer font, String text, int width, boolean reverse) {
        return font.trim(text, Math.max(0, width), reverse);
    }
}
