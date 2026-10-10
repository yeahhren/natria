package net.caffeinemc.mods.sodium.client.util;

import org.joml.Vector4f;

public record FogParameters(float red, float green, float blue, float alpha, float environmentalStart, float environmentalEnd, float renderStart, float renderEnd, float cullDistance, int mode, float density) {
    public static final int MODE_LINEAR = 0;
    public static final int MODE_EXP = 1;
    public static final int MODE_EXP2 = 2;

    private static final float FULLY_FOGGED = (float) Math.log(255.0);

    public static final FogParameters NONE = new FogParameters(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, MODE_LINEAR, 0.0f);

    public FogParameters(float red, float green, float blue, float alpha, float environmentalStart, float environmentalEnd, float renderStart, float renderEnd) {
        this(red, green, blue, alpha, environmentalStart, environmentalEnd, renderStart, renderEnd, Float.isNaN(environmentalEnd) ? renderEnd : Math.min(renderEnd, environmentalEnd), MODE_LINEAR, 0.0f);
    }

    public FogParameters(Vector4f color, FogParameters old) {
        this(color.x, color.y, color.z, color.w, old.environmentalStart, old.environmentalEnd, old.renderStart, old.renderEnd, old.cullDistance, old.mode, old.density);
    }

    public static FogParameters linear(float red, float green, float blue, float start, float end) {
        return new FogParameters(red, green, blue, 1.0f, start, end, Float.MAX_VALUE, -Float.MAX_VALUE, end, MODE_LINEAR, 0.0f);
    }

    public static FogParameters exponential(float red, float green, float blue, int mode, float density) {
        float cullDistance;

        if (density <= 0.0f) {
            cullDistance = Float.MAX_VALUE;
        } else if (mode == MODE_EXP2) {
            cullDistance = (float) Math.sqrt(FULLY_FOGGED) / density;
        } else {
            cullDistance = FULLY_FOGGED / density;
        }

        return new FogParameters(red, green, blue, 1.0f, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, cullDistance, mode, density);
    }
}
