package net.caffeinemc.mods.sodium.client.gui.input;

public record MouseButtonEvent(double x, double y, int button, int modifiers) {
    public boolean hasShiftDown() {
        return (this.modifiers & InputConstants.MOD_SHIFT) != 0;
    }

    public boolean hasControlDown() {
        return (this.modifiers & InputConstants.MOD_CONTROL) != 0;
    }

    public boolean hasAltDown() {
        return (this.modifiers & InputConstants.MOD_ALT) != 0;
    }
}
