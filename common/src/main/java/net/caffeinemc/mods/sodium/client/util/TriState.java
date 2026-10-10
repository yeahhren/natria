package net.caffeinemc.mods.sodium.client.util;

public enum TriState {
    FALSE,
    DEFAULT,
    TRUE;

    public static TriState of(boolean bool) {
        return bool ? TRUE : FALSE;
    }

    public boolean toBoolean(boolean fallback) {
        return switch (this) {
            case TRUE -> true;
            case FALSE -> false;
            case DEFAULT -> fallback;
        };
    }
}
