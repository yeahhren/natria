package net.caffeinemc.mods.sodium.client.gui.input;

import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;

public class WheelInput {
    private static final Field EVENT_DELTA = findEventDelta();

    public static double eventDelta() {
        if (EVENT_DELTA != null) {
            try {
                return EVENT_DELTA.getDouble(null);
            } catch (IllegalAccessException ignored) {
            }
        }

        return Mouse.getEventDWheel() / 120.0;
    }

    private static Field findEventDelta() {
        try {
            Field field = Mouse.class.getDeclaredField("eventWheelDelta");

            if (field.getType() != double.class) {
                return null;
            }

            field.setAccessible(true);

            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
