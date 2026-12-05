package io.mikaple.crythst.creative.worldedit;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Clipboard shared by {@code //copy}/{@code //cut}/{@code //paste} and Axiom
 * blueprint-style operations.
 *
 * <p>Wraps Crythst's {@link RegionSnapshot} (which already captures block
 * entities) and applies a non-destructive rotation/mirror at paste time.</p>
 */
public final class Clipboard {
    private final ResourceKey<Level> dimension;
    private final RegionSnapshot snapshot;
    private final BlockPos sourceMin;
    private Rotation rotation = Rotation.NONE;
    private Mirror mirror = Mirror.NONE;

    public Clipboard(ResourceKey<Level> dimension, RegionSnapshot snapshot, BlockPos sourceMin) {
        this.dimension = Objects.requireNonNull(dimension, "dimension");
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        this.sourceMin = Objects.requireNonNull(sourceMin, "sourceMin").immutable();
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    public RegionSnapshot snapshot() {
        return snapshot;
    }

    public BlockPos sourceMin() {
        return sourceMin;
    }

    public Rotation rotation() {
        return rotation;
    }

    public Mirror mirror() {
        return mirror;
    }

    public void rotate(Rotation rotation) {
        this.rotation = Objects.requireNonNull(rotation, "rotation");
    }

    public void mirror(Mirror mirror) {
        this.mirror = Objects.requireNonNull(mirror, "mirror");
    }

    public int sizeX() {
        return rotatedXSize();
    }

    public int sizeY() {
        return snapshot.sizeY();
    }

    public int sizeZ() {
        return rotatedZSize();
    }

    /** Builds paste changes with the clipboard minimum at {@code targetMin}. */
    public List<BlockChange> pasteChanges(BlockPos targetMin, boolean includeAir) {
        Objects.requireNonNull(targetMin, "targetMin");
        final int sx = snapshot.sizeX();
        final int sy = snapshot.sizeY();
        final int sz = snapshot.sizeZ();
        final int rx = rotatedXSize();
        final int rz = rotatedZSize();
        final List<BlockChange> changes = new ArrayList<>();
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++) {
                    final int[] rotated = rotateLocal(x, z, sx, sz);
                    final int mx = mirror == Mirror.LEFT_RIGHT ? rx - 1 - rotated[0] : rotated[0];
                    final int mz = mirror == Mirror.FRONT_BACK ? rz - 1 - rotated[1] : rotated[1];
                    final BlockState state = snapshot.stateAt(x, y, z);
                    if (state.isAir() && !includeAir) {
                        continue;
                    }
                    BlockState transformed = state.rotate(rotation);
                    if (mirror != Mirror.NONE) {
                        transformed = transformed.mirror(mirror);
                    }
                    final BlockPos world = new BlockPos(
                            targetMin.getX() + mx, targetMin.getY() + y, targetMin.getZ() + mz);
                    final CompoundTag data = sanitize(snapshot.blockEntityAt(x, y, z));
                    changes.add(new BlockChange(world, transformed, data, null));
                }
            }
        }
        return changes;
    }

    public String describe() {
        return "clipboard " + sizeX() + "x" + sizeY() + "x" + sizeZ()
                + " rotation=" + rotation + " mirror=" + mirror;
    }

    private int rotatedXSize() {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> snapshot.sizeZ();
            default -> snapshot.sizeX();
        };
    }

    private int rotatedZSize() {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> snapshot.sizeX();
            default -> snapshot.sizeZ();
        };
    }

    private int[] rotateLocal(int x, int z, int sx, int sz) {
        return switch (rotation) {
            case CLOCKWISE_90 -> new int[]{z, sx - 1 - x};
            case CLOCKWISE_180 -> new int[]{sx - 1 - x, sz - 1 - z};
            case COUNTERCLOCKWISE_90 -> new int[]{sz - 1 - z, x};
            default -> new int[]{x, z};
        };
    }

    private static CompoundTag sanitize(CompoundTag tag) {
        if (tag == null) {
            return null;
        }
        final CompoundTag copy = tag.copy();
        // Vanilla block-entity loaders expect the position of the new block,
        // not the copied source position.
        copy.remove("x");
        copy.remove("y");
        copy.remove("z");
        return copy;
    }
}
