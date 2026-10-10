package net.caffeinemc.mods.sodium.client.gui.cursor;

import org.lwjgl.sdl.SDLMouse;
import pl.tomgirl.pylon.window.MainThread;

public class CursorType {
    private final String name;
    private final int systemCursor;
    private long handle;
    private boolean failed;

    CursorType(String name, int systemCursor) {
        this.name = name;
        this.systemCursor = systemCursor;
    }

    public String name() {
        return this.name;
    }

    void select() {
        if (this.failed) {
            return;
        }

        MainThread.run(() -> {
            if (this.handle == 0L) {
                this.handle = SDLMouse.SDL_CreateSystemCursor(this.systemCursor);

                if (this.handle == 0L) {
                    this.failed = true;
                    return;
                }
            }

            SDLMouse.SDL_SetCursor(this.handle);
        });
    }

    @Override
    public String toString() {
        return this.name;
    }
}
