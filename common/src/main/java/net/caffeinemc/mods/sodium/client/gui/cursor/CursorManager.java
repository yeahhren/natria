package net.caffeinemc.mods.sodium.client.gui.cursor;

public class CursorManager {
    private static CursorType current = CursorTypes.ARROW;

    public static void apply(CursorType cursor) {
        if (cursor == current) {
            return;
        }

        current = cursor;
        cursor.select();
    }

    public static void reset() {
        apply(CursorTypes.ARROW);
    }
}
