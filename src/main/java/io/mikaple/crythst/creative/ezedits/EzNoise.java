package io.mikaple.crythst.creative.ezedits;

/**
 * Small deterministic noise helpers used by ezEdits ports.
 *
 * <p>The generators are intentionally dependency-free: they only need integer
 * coordinates and a seed so texture/surface/terrain commands stay reproducible
 * across a server restart and are trivial to unit test.</p>
 */
final class EzNoise {
    private static final int PRIME_X = 0x9E3779B1;
    private static final int PRIME_Y = 0x85EBCA77;
    private static final int PRIME_Z = 0xC2B2AE3D;

    private EzNoise() {
    }

    /** Integer avalanche mix (Pelle Evensen style constants). */
    static int mix(int value) {
        int hash = value;
        hash ^= hash >>> 16;
        hash *= 0x7FEB352D;
        hash ^= hash >>> 15;
        hash *= 0x846CA68B;
        hash ^= hash >>> 16;
        return hash;
    }

    /** Stable hash for a 3D position and seed. */
    static int hash(int x, int y, int z, int seed) {
        int hash = mix(seed);
        hash = mix(hash ^ (x * PRIME_X));
        hash = mix(hash ^ (y * PRIME_Y));
        hash = mix(hash ^ (z * PRIME_Z));
        return hash;
    }

    /** Stable pseudo-random value in {@code [0, 1)}. */
    static double hash01(int x, int y, int z, int seed) {
        return (hash(x, y, z, seed) >>> 8) / 16777216.0;
    }

    static double fade(double value) {
        return value * value * value * (value * (value * 6.0 - 15.0) + 10.0);
    }

    static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    static int floorDiv(int value, int divisor) {
        return Math.floorDiv(value, divisor);
    }

    static int floorDiv(double value, double divisor) {
        return (int) Math.floor(value / divisor);
    }

    /** Bilinear value noise in {@code [0, 1]}. */
    static double value2(double x, double z, int seed) {
        final int x0 = (int) Math.floor(x);
        final int z0 = (int) Math.floor(z);
        final double fx = x - x0;
        final double fz = z - z0;
        final double u = fade(fx);
        final double v = fade(fz);
        final double a = hash01(x0, 0, z0, seed);
        final double b = hash01(x0 + 1, 0, z0, seed);
        final double c = hash01(x0, 0, z0 + 1, seed);
        final double d = hash01(x0 + 1, 0, z0 + 1, seed);
        return lerp(lerp(a, b, u), lerp(c, d, u), v);
    }

    /** Trilinear value noise in {@code [0, 1]}. */
    static double value3(double x, double y, double z, int seed) {
        final int x0 = (int) Math.floor(x);
        final int y0 = (int) Math.floor(y);
        final int z0 = (int) Math.floor(z);
        final double u = fade(x - x0);
        final double v = fade(y - y0);
        final double w = fade(z - z0);
        final double c000 = hash01(x0, y0, z0, seed);
        final double c100 = hash01(x0 + 1, y0, z0, seed);
        final double c010 = hash01(x0, y0 + 1, z0, seed);
        final double c110 = hash01(x0 + 1, y0 + 1, z0, seed);
        final double c001 = hash01(x0, y0, z0 + 1, seed);
        final double c101 = hash01(x0 + 1, y0, z0 + 1, seed);
        final double c011 = hash01(x0, y0 + 1, z0 + 1, seed);
        final double c111 = hash01(x0 + 1, y0 + 1, z0 + 1, seed);
        final double near = lerp(lerp(c000, c100, u), lerp(c010, c110, u), v);
        final double far = lerp(lerp(c001, c101, u), lerp(c011, c111, u), v);
        return lerp(near, far, w);
    }

    /** Fractal Brownian motion over {@link #value2(double, double, int)}. */
    static double fbm2(double x, double z, int octaves, int seed) {
        double sum = 0.0;
        double amplitude = 1.0;
        double normalisation = 0.0;
        double frequencyX = x;
        double frequencyZ = z;
        for (int octave = 0; octave < Math.max(1, octaves); octave++) {
            sum += amplitude * value2(frequencyX, frequencyZ, seed + octave * 131);
            normalisation += amplitude;
            frequencyX *= 2.0;
            frequencyZ *= 2.0;
            amplitude *= 0.5;
        }
        return normalisation == 0.0 ? 0.0 : sum / normalisation;
    }

    /** Fractal Brownian motion over {@link #value3(double, double, double, int)}. */
    static double fbm3(double x, double y, double z, int octaves, int seed) {
        double sum = 0.0;
        double amplitude = 1.0;
        double normalisation = 0.0;
        double frequencyX = x;
        double frequencyY = y;
        double frequencyZ = z;
        for (int octave = 0; octave < Math.max(1, octaves); octave++) {
            sum += amplitude * value3(frequencyX, frequencyY, frequencyZ,
                    seed + octave * 197);
            normalisation += amplitude;
            frequencyX *= 2.0;
            frequencyY *= 2.0;
            frequencyZ *= 2.0;
            amplitude *= 0.5;
        }
        return normalisation == 0.0 ? 0.0 : sum / normalisation;
    }

    /**
     * Hash of the nearest Voronoi cell in {@code [0, 1)}.
     *
     * <p>Only the 27 surrounding cells are inspected, which keeps the result
     * stable for negative coordinates without a large search.</p>
     */
    static double voronoiCell3(double x, double y, double z, int seed) {
        final int cellX = (int) Math.floor(x);
        final int cellY = (int) Math.floor(y);
        final int cellZ = (int) Math.floor(z);
        double best = Double.MAX_VALUE;
        int bestX = cellX;
        int bestY = cellY;
        int bestZ = cellZ;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    final int gx = cellX + dx;
                    final int gy = cellY + dy;
                    final int gz = cellZ + dz;
                    final double fx = gx + hash01(gx, gy, gz, seed);
                    final double fy = gy + hash01(gx, gy, gz, seed + 1);
                    final double fz = gz + hash01(gx, gy, gz, seed + 2);
                    final double ox = fx - x;
                    final double oy = fy - y;
                    final double oz = fz - z;
                    final double distance = ox * ox + oy * oy + oz * oz;
                    if (distance < best) {
                        best = distance;
                        bestX = gx;
                        bestY = gy;
                        bestZ = gz;
                    }
                }
            }
        }
        return hash01(bestX, bestY, bestZ, seed + 3);
    }

    /** Hash of a blocky cell at the given scale. */
    static double cellHash(int x, int y, int z, double scale, int seed) {
        final double size = Math.max(1.0, scale);
        return hash01(floorDiv(x, size), floorDiv(y, size), floorDiv(z, size), seed);
    }

    /** Maps a value in {@code [0, 1]} to a palette index. */
    static int paletteIndex(double value, int size) {
        if (size <= 1) {
            return 0;
        }
        final int index = (int) Math.floor(value * size);
        return Math.max(0, Math.min(size - 1, index));
    }
}
