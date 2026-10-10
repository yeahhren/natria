package net.caffeinemc.mods.sodium.client.gui.components;

public record ScreenRectangle(int left, int top, int width, int height) {
    private static final ScreenRectangle EMPTY = new ScreenRectangle(0, 0, 0, 0);

    public static ScreenRectangle empty() {
        return EMPTY;
    }

    public int right() {
        return this.left + this.width;
    }

    public int bottom() {
        return this.top + this.height;
    }
}
