package net.caffeinemc.mods.sodium.client.render.oit;

public class OitSettings {
    public static final int MAX_TRANSMITTANCE_TARGETS = 4;

    private static int coefficientCount = 8;

    public static int coefficientCount() {
        return coefficientCount;
    }

    public static int transmittanceTargetCount() {
        return coefficientCount / 4;
    }

    public static int waveletRank() {
        return Integer.numberOfTrailingZeros(coefficientCount) - 1;
    }

    public static void setCoefficientCount(int count) {
        if (count != 4 && count != 8 && count != 16) {
            throw new IllegalArgumentException("Unsupported OIT coefficient count: " + count);
        }

        coefficientCount = count;
    }
}
