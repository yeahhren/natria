package net.caffeinemc.mods.sodium.client.gui.cursor;

import org.lwjgl.sdl.SDLMouse;

public class CursorTypes {
    public static final CursorType ARROW = new CursorType("arrow", SDLMouse.SDL_SYSTEM_CURSOR_DEFAULT);
    public static final CursorType IBEAM = new CursorType("ibeam", SDLMouse.SDL_SYSTEM_CURSOR_TEXT);
    public static final CursorType CROSSHAIR = new CursorType("crosshair", SDLMouse.SDL_SYSTEM_CURSOR_CROSSHAIR);
    public static final CursorType POINTING_HAND = new CursorType("pointing_hand", SDLMouse.SDL_SYSTEM_CURSOR_POINTER);
    public static final CursorType RESIZE_NS = new CursorType("resize_ns", SDLMouse.SDL_SYSTEM_CURSOR_NS_RESIZE);
    public static final CursorType RESIZE_EW = new CursorType("resize_ew", SDLMouse.SDL_SYSTEM_CURSOR_EW_RESIZE);
    public static final CursorType RESIZE_ALL = new CursorType("resize_all", SDLMouse.SDL_SYSTEM_CURSOR_MOVE);
    public static final CursorType NOT_ALLOWED = new CursorType("not_allowed", SDLMouse.SDL_SYSTEM_CURSOR_NOT_ALLOWED);
}
