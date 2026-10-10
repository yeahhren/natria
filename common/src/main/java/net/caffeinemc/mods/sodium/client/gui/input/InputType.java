package net.caffeinemc.mods.sodium.client.gui.input;

public enum InputType {
    NONE,
    MOUSE,
    KEYBOARD_ARROW,
    KEYBOARD_TAB;

    private static InputType last = NONE;

    public static InputType getLast() {
        return last;
    }

    public static void setLast(InputType type) {
        last = type;
    }

    public boolean isKeyboard() {
        return this == KEYBOARD_ARROW || this == KEYBOARD_TAB;
    }
}
