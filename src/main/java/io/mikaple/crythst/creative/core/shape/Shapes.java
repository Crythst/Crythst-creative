package io.mikaple.crythst.creative.core.shape;

import io.mikaple.crythst.creative.core.selection.Selection;
import net.minecraft.core.BlockPos;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Shape generators shared by WorldEdit, Axiom, GoBrush and VoxelSniper.
 *
 * <p>Every generator reports positions through a {@link Sink} that can stop
 * iteration when an edit limit is reached. Shapes never touch the world.</p>
 */
public final class Shapes {
    @FunctionalInterface
    public interface Sink {
        /** @return {@code false} to stop generating */
        boolean accept(int x, int y, int z);
    }

    private Shapes() {
    }

    public static boolean cuboid(BlockPos first, BlockPos second, boolean hollow, Sink sink) {
        final int minX = Math.min(first.getX(), second.getX());
        final int minY = Math.min(first.getY(), second.getY());
        final int minZ = Math.min(first.getZ(), second.getZ());
        final int maxX = Math.max(first.getX(), second.getX());
        final int maxY = Math.max(first.getY(), second.getY());
        final int maxZ = Math.max(first.getZ(), second.getZ());
        return cuboid(minX, minY, minZ, maxX, maxY, maxZ, hollow, sink);
    }

    public static boolean cuboid(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                 boolean hollow, Sink sink) {
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    if (hollow && x != minX && x != maxX && y != minY && y != maxY
                            && z != minZ && z != maxZ) {
                        continue;
                    }
                    if (!sink.accept(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static boolean sphere(double centerX, double centerY, double centerZ,
                                 double radiusX, double radiusY, double radiusZ,
                                 boolean hollow, Sink sink) {
        final double rx = Math.max(0.5, radiusX);
        final double ry = Math.max(0.5, radiusY);
        final double rz = Math.max(0.5, radiusZ);
        final int minX = (int) Math.floor(centerX - rx);
        final int maxX = (int) Math.ceil(centerX + rx);
        final int minY = (int) Math.floor(centerY - ry);
        final int maxY = (int) Math.ceil(centerY + ry);
        final int minZ = (int) Math.floor(centerZ - rz);
        final int maxZ = (int) Math.ceil(centerZ + rz);
        final double innerX = Math.max(0.0, rx - 1.0);
        final double innerY = Math.max(0.0, ry - 1.0);
        final double innerZ = Math.max(0.0, rz - 1.0);
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    final double dx = (x + 0.5 - centerX) / rx;
                    final double dy = (y + 0.5 - centerY) / ry;
                    final double dz = (z + 0.5 - centerZ) / rz;
                    final double d = dx * dx + dy * dy + dz * dz;
                    if (d > 1.0) {
                        continue;
                    }
                    if (hollow && innerX > 0.0 && innerY > 0.0 && innerZ > 0.0) {
                        final double ix = (x + 0.5 - centerX) / innerX;
                        final double iy = (y + 0.5 - centerY) / innerY;
                        final double iz = (z + 0.5 - centerZ) / innerZ;
                        if (ix * ix + iy * iy + iz * iz <= 1.0) {
                            continue;
                        }
                    }
                    if (!sink.accept(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static boolean cylinder(double centerX, double centerZ, double radius,
                                   int minY, int maxY, boolean hollow, Sink sink) {
        final double r = Math.max(0.5, radius);
        final double inner = Math.max(0.0, r - 1.0);
        for (int y = minY; y <= maxY; y++) {
            for (int z = (int) Math.floor(centerZ - r); z <= (int) Math.ceil(centerZ + r); z++) {
                for (int x = (int) Math.floor(centerX - r); x <= (int) Math.ceil(centerX + r); x++) {
                    final double dx = x + 0.5 - centerX;
                    final double dz = z + 0.5 - centerZ;
                    final double d = dx * dx + dz * dz;
                    if (d > r * r) {
                        continue;
                    }
                    if (hollow && inner > 0.0 && d <= inner * inner) {
                        continue;
                    }
                    if (!sink.accept(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Vertical cone with the base at {@code baseY} and the tip at {@code baseY + height}. */
    public static boolean cone(double centerX, double centerZ, double radius,
                               int baseY, int height, boolean hollow, Sink sink) {
        if (height <= 0) {
            return true;
        }
        for (int i = 0; i < height; i++) {
            final double t = 1.0 - (double) i / height;
            final double layerRadius = Math.max(0.5, radius * t);
            if (!cylinder(centerX, centerZ, layerRadius, baseY + i, baseY + i,
                    hollow, sink)) {
                return false;
            }
        }
        return true;
    }

    /** 3D Bresenham line. */
    public static boolean line(BlockPos from, BlockPos to, Sink sink) {
        int x = from.getX();
        int y = from.getY();
        int z = from.getZ();
        final int dx = Math.abs(to.getX() - x);
        final int dy = Math.abs(to.getY() - y);
        final int dz = Math.abs(to.getZ() - z);
        final int sx = x < to.getX() ? 1 : -1;
        final int sy = y < to.getY() ? 1 : -1;
        final int sz = z < to.getZ() ? 1 : -1;
        int err = dx - dy;
        int err2 = dx - dz;
        int guard = 0;
        final int maxSteps = dx + dy + dz + 3;
        while (guard++ <= maxSteps) {
            if (!sink.accept(x, y, z)) {
                return false;
            }
            if (x == to.getX() && y == to.getY() && z == to.getZ()) {
                return true;
            }
            final int e2 = 2 * err;
            final int e3 = 2 * err2;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
            if (e3 > -dz) {
                err2 -= dz;
                z += sz;
            }
            if (e3 < dx) {
                err2 += dx;
            }
        }
        return true;
    }

    public static boolean walls(Selection selection, Sink sink) {
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int x = selection.minX(); x <= selection.maxX(); x++) {
                if (!sink.accept(x, y, selection.minZ())) {
                    return false;
                }
                if (selection.minZ() != selection.maxZ()
                        && !sink.accept(x, y, selection.maxZ())) {
                    return false;
                }
            }
            for (int z = selection.minZ() + 1; z <= selection.maxZ() - 1; z++) {
                if (!sink.accept(selection.minX(), y, z)) {
                    return false;
                }
                if (selection.minX() != selection.maxX()
                        && !sink.accept(selection.maxX(), y, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean faces(Selection selection, Sink sink) {
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final boolean shell = x == selection.minX() || x == selection.maxX()
                            || y == selection.minY() || y == selection.maxY()
                            || z == selection.minZ() || z == selection.maxZ();
                    if (shell && !sink.accept(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Runs a generator while a position is inside the selection. */
    public static boolean inside(Selection selection, Sink sink) {
        return cuboid(selection.min(), selection.max(), false, sink);
    }

    /** Returns a predicate for a shape, useful for masks and previews. */
    public static Predicate<BlockPos> predicate(Selection selection) {
        Objects.requireNonNull(selection, "selection");
        return selection::contains;
    }
}
