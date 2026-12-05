package io.mikaple.crythst.creative.core.selection;

import io.mikaple.crythst.api.world.RegionBounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Objects;

/**
 * Immutable inclusive cuboid selection in one dimension.
 *
 * <p>All ports (WorldEdit regions, Axiom operations, GoBrush masks, plot
 * claims) use this type instead of carrying two ad-hoc {@link BlockPos} fields.
 * Positions are always block coordinates and both corners are inclusive.</p>
 */
public record Selection(ResourceKey<Level> dimension, BlockPos first, BlockPos second) {
    public Selection {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        first = first.immutable();
        second = second.immutable();
    }

    public static Selection of(ResourceKey<Level> dimension, BlockPos first, BlockPos second) {
        return new Selection(dimension, first, second);
    }

    public int minX() {
        return Math.min(first.getX(), second.getX());
    }

    public int minY() {
        return Math.min(first.getY(), second.getY());
    }

    public int minZ() {
        return Math.min(first.getZ(), second.getZ());
    }

    public int maxX() {
        return Math.max(first.getX(), second.getX());
    }

    public int maxY() {
        return Math.max(first.getY(), second.getY());
    }

    public int maxZ() {
        return Math.max(first.getZ(), second.getZ());
    }

    public BlockPos min() {
        return new BlockPos(minX(), minY(), minZ());
    }

    public BlockPos max() {
        return new BlockPos(maxX(), maxY(), maxZ());
    }

    public int sizeX() {
        return maxX() - minX() + 1;
    }

    public int sizeY() {
        return maxY() - minY() + 1;
    }

    public int sizeZ() {
        return maxZ() - minZ() + 1;
    }

    public long volume() {
        return (long) sizeX() * (long) sizeY() * (long) sizeZ();
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= minX() && pos.getX() <= maxX()
                && pos.getY() >= minY() && pos.getY() <= maxY()
                && pos.getZ() >= minZ() && pos.getZ() <= maxZ();
    }

    public Selection expand(int dx, int dy, int dz) {
        return new Selection(dimension,
                new BlockPos(minX() - dx, minY() - dy, minZ() - dz),
                new BlockPos(maxX() + dx, maxY() + dy, maxZ() + dz));
    }

    public Selection shift(int dx, int dy, int dz) {
        return new Selection(dimension,
                first.offset(dx, dy, dz), second.offset(dx, dy, dz));
    }

    public RegionBounds bounds() {
        return RegionBounds.fromCorners(first, second);
    }

    public Selection withFirst(BlockPos pos) {
        return new Selection(dimension, pos, second);
    }

    public Selection withSecond(BlockPos pos) {
        return new Selection(dimension, first, pos);
    }

    public String describe() {
        return sizeX() + "x" + sizeY() + "x" + sizeZ()
                + " (" + minX() + "," + minY() + "," + minZ() + ")..("
                + maxX() + "," + maxY() + "," + maxZ() + ")";
    }
}
