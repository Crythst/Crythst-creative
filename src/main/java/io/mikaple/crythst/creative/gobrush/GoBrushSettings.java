package io.mikaple.crythst.creative.gobrush;

/**
 * GoBrush-style heightmap brush settings.
 *
 * <p>GoBrush does not use WorldEdit patterns; it pushes or pulls the existing
 * terrain surface using a grayscale heightmap. The settings are separate from
 * {@code CreativeSession.BrushSettings} so a player can keep a WorldEdit brush
 * and a GoBrush heightmap brush bound at the same time.</p>
 */
public record GoBrushSettings(
        boolean enabled,
        int size,
        int intensity,
        String brush,
        boolean directionUp,
        boolean flat,
        boolean threeD,
        boolean autoRotate
) {
    public static final int DEFAULT_SIZE = 15;
    public static final int DEFAULT_INTENSITY = 4;
    public static final int MIN_SIZE = 5;
    public static final int MAX_SIZE = 305;
    public static final int MAX_INTENSITY = 10;
    public static final GoBrushSettings DEFAULT = new GoBrushSettings(
            false, DEFAULT_SIZE, DEFAULT_INTENSITY, "sphere", true, false, false, true);

    public GoBrushSettings withEnabled(boolean value) {
        return new GoBrushSettings(value, size, intensity, brush, directionUp, flat, threeD,
                autoRotate);
    }

    public GoBrushSettings withSize(int value) {
        return new GoBrushSettings(enabled, value, intensity, brush, directionUp, flat, threeD,
                autoRotate);
    }

    public GoBrushSettings withIntensity(int value) {
        return new GoBrushSettings(enabled, size, value, brush, directionUp, flat, threeD,
                autoRotate);
    }

    public GoBrushSettings withBrush(String value) {
        return new GoBrushSettings(enabled, size, intensity, value, directionUp, flat, threeD,
                autoRotate);
    }

    public GoBrushSettings withDirectionUp(boolean value) {
        return new GoBrushSettings(enabled, size, intensity, brush, value, flat, threeD,
                autoRotate);
    }

    public GoBrushSettings withFlat(boolean value) {
        return new GoBrushSettings(enabled, size, intensity, brush, directionUp, value, threeD,
                autoRotate);
    }

    public GoBrushSettings withThreeD(boolean value) {
        return new GoBrushSettings(enabled, size, intensity, brush, directionUp, flat, value,
                autoRotate);
    }

    public GoBrushSettings withAutoRotate(boolean value) {
        return new GoBrushSettings(enabled, size, intensity, brush, directionUp, flat, threeD,
                value);
    }
}
