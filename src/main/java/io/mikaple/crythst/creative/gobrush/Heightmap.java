package io.mikaple.crythst.creative.gobrush;

import java.awt.image.BufferedImage;
import java.util.Objects;

/**
 * Normalised grayscale heightmap. Values are {@code 0..1}.
 *
 * <p>Built-in maps are generated procedurally instead of shipping GoBrush's
 * GPL assets. Users can drop their own PNG/JPG files into the config directory
 * and select them by name.</p>
 */
public final class Heightmap {
    private final int width;
    private final int height;
    private final float[] values;

    public Heightmap(int width, int height, float[] values) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("heightmap dimensions must be positive");
        }
        Objects.requireNonNull(values, "values");
        if (values.length != width * height) {
            throw new IllegalArgumentException("heightmap data length mismatch");
        }
        this.width = width;
        this.height = height;
        this.values = values.clone();
    }

    public static Heightmap fromImage(BufferedImage image) {
        final int w = image.getWidth();
        final int h = image.getHeight();
        final float[] data = new float[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                final int rgb = image.getRGB(x, y);
                final int r = (rgb >> 16) & 0xFF;
                final int g = (rgb >> 8) & 0xFF;
                final int b = rgb & 0xFF;
                data[y * w + x] = (r + g + b) / (3.0F * 255.0F);
            }
        }
        return new Heightmap(w, h, data);
    }

    public static Heightmap sphere() {
        return procedural(64, (u, v) -> {
            final double dx = u * 2.0 - 1.0;
            final double dz = v * 2.0 - 1.0;
            final double d = dx * dx + dz * dz;
            return d >= 1.0 ? 0.0 : Math.sqrt(1.0 - d);
        });
    }

    public static Heightmap mountain() {
        return procedural(64, (u, v) -> {
            final double dx = u * 2.0 - 1.0;
            final double dz = v * 2.0 - 1.0;
            final double d = Math.min(1.0, dx * dx + dz * dz);
            return Math.pow(1.0 - d, 1.7);
        });
    }

    public static Heightmap crater() {
        return procedural(64, (u, v) -> {
            final double dx = u * 2.0 - 1.0;
            final double dz = v * 2.0 - 1.0;
            final double d = Math.sqrt(dx * dx + dz * dz);
            if (d >= 1.0) {
                return 0.0;
            }
            return Math.max(0.0, 1.0 - Math.abs(d - 0.62) * 4.0);
        });
    }

    public static Heightmap cliff() {
        return procedural(64, (u, v) -> {
            final double edge = Math.min(1.0, Math.max(0.0, (u - 0.45) * 4.0));
            final double falloff = Math.max(0.0, 1.0 - Math.abs(v * 2.0 - 1.0));
            return edge * falloff;
        });
    }

    public static Heightmap hills() {
        return procedural(64, (u, v) -> {
            final double dx = u * 2.0 - 1.0;
            final double dz = v * 2.0 - 1.0;
            final double d = Math.min(1.0, dx * dx + dz * dz);
            return (1.0 - d) * (0.55 + 0.25 * Math.sin(u * 18.0) * Math.cos(v * 18.0));
        });
    }

    public static Heightmap volcano() {
        return procedural(64, (u, v) -> {
            final double dx = u * 2.0 - 1.0;
            final double dz = v * 2.0 - 1.0;
            final double d = Math.sqrt(dx * dx + dz * dz);
            if (d >= 1.0) {
                return 0.0;
            }
            final double cone = 1.0 - d;
            final double vent = d < 0.16 ? 0.25 : 0.0;
            return Math.max(0.0, cone - vent);
        });
    }

    public static Heightmap procedural(int size, SampleFunction function) {
        final float[] data = new float[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                data[y * size + x] = (float) Math.clamp(
                        function.sample((x + 0.5) / size, (y + 0.5) / size), 0.0, 1.0);
            }
        }
        return new Heightmap(size, size, data);
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Normalised sample with bilinear interpolation. */
    public float sample(double u, double v) {
        final double cx = Math.clamp(u, 0.0, 1.0) * (width - 1);
        final double cy = Math.clamp(v, 0.0, 1.0) * (height - 1);
        final int x0 = (int) Math.floor(cx);
        final int y0 = (int) Math.floor(cy);
        final int x1 = Math.min(width - 1, x0 + 1);
        final int y1 = Math.min(height - 1, y0 + 1);
        final double fx = cx - x0;
        final double fy = cy - y0;
        final float a = values[y0 * width + x0];
        final float b = values[y0 * width + x1];
        final float c = values[y1 * width + x0];
        final float d = values[y1 * width + x1];
        final double top = a + (b - a) * fx;
        final double bottom = c + (d - c) * fx;
        return (float) (top + (bottom - top) * fy);
    }

    @FunctionalInterface
    public interface SampleFunction {
        double sample(double u, double v);
    }
}
