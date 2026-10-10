package me.flashyreese.mods.reeses_sodium_options.compat;

import net.minecraft.SharedConstants;

public class Strings {
    public static int offsetByCodepoints(String text, int start, int offset) {
        int index = start;
        int length = text.length();

        if (offset >= 0) {
            for (int i = 0; index < length && i < offset; i++) {
                if (Character.isHighSurrogate(text.charAt(index++)) && index < length && Character.isLowSurrogate(text.charAt(index))) {
                    index++;
                }
            }
        } else {
            for (int i = offset; index > 0 && i < 0; i++) {
                index--;

                if (Character.isLowSurrogate(text.charAt(index)) && index > 0 && Character.isHighSurrogate(text.charAt(index - 1))) {
                    index--;
                }
            }
        }

        return index;
    }

    public static String filterText(String text) {
        StringBuilder builder = new StringBuilder(text.length());

        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);

            if (SharedConstants.isValidChatChar(character)) {
                builder.append(character);
            }
        }

        return builder.toString();
    }
}
