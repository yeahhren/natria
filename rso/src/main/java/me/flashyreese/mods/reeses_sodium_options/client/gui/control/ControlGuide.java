package me.flashyreese.mods.reeses_sodium_options.client.gui.control;

import net.minecraft.text.Text;

public record ControlGuide(Input input, Text label) {
    public static ControlGuide press(Text label) {
        return new ControlGuide(Input.PRESS, label);
    }

    public static ControlGuide navigationLeftRight(Text label) {
        return new ControlGuide(Input.NAVIGATION_LEFT_RIGHT, label);
    }

    public static ControlGuide previousTab(Text label) {
        return new ControlGuide(Input.PREVIOUS_TAB, label);
    }

    public static ControlGuide nextTab(Text label) {
        return new ControlGuide(Input.NEXT_TAB, label);
    }

    public enum Input {
        PRESS,
        NAVIGATION_LEFT_RIGHT,
        PREVIOUS_TAB,
        NEXT_TAB
    }
}
