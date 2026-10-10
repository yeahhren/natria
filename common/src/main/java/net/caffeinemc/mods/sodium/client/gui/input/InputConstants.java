package net.caffeinemc.mods.sodium.client.gui.input;

import org.lwjgl.input.Keyboard;

public class InputConstants {
    public static final int MOUSE_BUTTON_LEFT = 0;
    public static final int MOUSE_BUTTON_RIGHT = 1;
    public static final int MOUSE_BUTTON_MIDDLE = 2;

    public static final int MOD_SHIFT = 1;
    public static final int MOD_CONTROL = 2;
    public static final int MOD_ALT = 4;

    public static final int KEY_ESCAPE = Keyboard.KEY_ESCAPE;
    public static final int KEY_RETURN = Keyboard.KEY_RETURN;
    public static final int KEY_NUMPADENTER = Keyboard.KEY_NUMPADENTER;
    public static final int KEY_SPACE = Keyboard.KEY_SPACE;
    public static final int KEY_TAB = Keyboard.KEY_TAB;
    public static final int KEY_BACKSPACE = Keyboard.KEY_BACK;
    public static final int KEY_DELETE = Keyboard.KEY_DELETE;
    public static final int KEY_LEFT = Keyboard.KEY_LEFT;
    public static final int KEY_RIGHT = Keyboard.KEY_RIGHT;
    public static final int KEY_UP = Keyboard.KEY_UP;
    public static final int KEY_DOWN = Keyboard.KEY_DOWN;
    public static final int KEY_HOME = Keyboard.KEY_HOME;
    public static final int KEY_END = Keyboard.KEY_END;
    public static final int KEY_A = Keyboard.KEY_A;
    public static final int KEY_D = Keyboard.KEY_D;
    public static final int KEY_P = Keyboard.KEY_P;
    public static final int KEY_T = Keyboard.KEY_T;
    public static final int KEY_F = Keyboard.KEY_F;
    public static final int KEY_U = Keyboard.KEY_U;
    public static final int KEY_C = Keyboard.KEY_C;
    public static final int KEY_V = Keyboard.KEY_V;
    public static final int KEY_X = Keyboard.KEY_X;
    public static final int KEY_Z = Keyboard.KEY_Z;
    public static final int KEY_PAGEUP = Keyboard.KEY_PRIOR;
    public static final int KEY_PAGEDOWN = Keyboard.KEY_NEXT;

    public static int currentModifiers() {
        int modifiers = 0;

        if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) {
            modifiers |= MOD_SHIFT;
        }

        if (Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL) ||
                Keyboard.isKeyDown(Keyboard.KEY_LMETA) || Keyboard.isKeyDown(Keyboard.KEY_RMETA)) {
            modifiers |= MOD_CONTROL;
        }

        if (Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU)) {
            modifiers |= MOD_ALT;
        }

        return modifiers;
    }

    public static boolean hasShiftDown() {
        return (currentModifiers() & MOD_SHIFT) != 0;
    }

    public static boolean hasControlDown() {
        return (currentModifiers() & MOD_CONTROL) != 0;
    }

    public static boolean hasAltDown() {
        return (currentModifiers() & MOD_ALT) != 0;
    }
}
