package net.caffeinemc.mods.sodium.client.gui.input;

public record KeyEvent(int key, int scancode, int modifiers) {
    public boolean hasShiftDown() {
        return (this.modifiers & InputConstants.MOD_SHIFT) != 0;
    }

    public boolean hasControlDown() {
        return (this.modifiers & InputConstants.MOD_CONTROL) != 0;
    }

    public boolean hasControlDownWithQuirk() {
        return this.hasControlDown();
    }

    public boolean isSelectAll() {
        return this.key == InputConstants.KEY_A && this.hasControlDown() && !this.hasShiftDown() && !this.hasAltDown();
    }

    public boolean isCopy() {
        return this.key == InputConstants.KEY_C && this.hasControlDown() && !this.hasShiftDown() && !this.hasAltDown();
    }

    public boolean isPaste() {
        return this.key == InputConstants.KEY_V && this.hasControlDown() && !this.hasShiftDown() && !this.hasAltDown();
    }

    public boolean isCut() {
        return this.key == InputConstants.KEY_X && this.hasControlDown() && !this.hasShiftDown() && !this.hasAltDown();
    }

    public boolean hasAltDown() {
        return (this.modifiers & InputConstants.MOD_ALT) != 0;
    }

    public boolean isEscape() {
        return this.key == InputConstants.KEY_ESCAPE;
    }

    public boolean isConfirmation() {
        return this.key == InputConstants.KEY_RETURN || this.key == InputConstants.KEY_NUMPADENTER;
    }

    public boolean isSelection() {
        return this.isConfirmation() || this.key == InputConstants.KEY_SPACE;
    }

    public boolean isCycleFocus() {
        return this.key == InputConstants.KEY_TAB;
    }

    public boolean isLeft() {
        return this.key == InputConstants.KEY_LEFT;
    }

    public boolean isRight() {
        return this.key == InputConstants.KEY_RIGHT;
    }

    public boolean isUp() {
        return this.key == InputConstants.KEY_UP;
    }

    public boolean isDown() {
        return this.key == InputConstants.KEY_DOWN;
    }
}
