package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Simplified selection-based cylinder/sphere deformation. */
final class EzDeform {
    private EzDeform() {
    }

    static EditEngine.Result cylindrify(CreativeSession session, ServerLevel level,
                                        Selection selection, int radius, String axisName) {
        if (selection.volume() <= 1) {
            return EditEngine.Result.EMPTY;
        }
        final char axis = axis(axisName);
        final double centerX = (selection.minX() + selection.maxX()) / 2.0 + 0.5;
        final double centerY = (selection.minY() + selection.maxY()) / 2.0 + 0.5;
        final double centerZ = (selection.minZ() + selection.maxZ()) / 2.0 + 0.5;
        final int wrapMin = switch (axis) {
            case 'x' -> selection.minZ();
            case 'z' -> selection.minX();
            default -> selection.minX();
        };
        final int wrapSize = switch (axis) {
            case 'x' -> selection.sizeZ();
            case 'z' -> selection.sizeX();
            default -> selection.sizeX();
        };
        final double wrapRadius = radius > 0 ? radius
                : Math.max(1.5, wrapSize / (2.0 * Math.PI));
        final Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    if (!EzTargets.solidish(state)) {
                        continue;
                    }
                    final int wrap = switch (axis) {
                        case 'x' -> z;
                        case 'z' -> x;
                        default -> x;
                    };
                    final int radial = switch (axis) {
                        case 'x' -> y;
                        case 'z' -> y;
                        default -> z;
                    };
                    final double radialCenter = switch (axis) {
                        case 'x' -> centerY;
                        case 'z' -> centerY;
                        default -> centerZ;
                    };
                    final double angle = 2.0 * Math.PI
                            * (wrap - wrapMin) / Math.max(1.0, wrapSize);
                    final double distance = Math.max(0.5,
                            wrapRadius + (radial + 0.5 - radialCenter));
                    final double cosine = Math.cos(angle) * distance;
                    final double sine = Math.sin(angle) * distance;
                    final BlockPos target = switch (axis) {
                        case 'x' -> new BlockPos(x,
                                (int) Math.round(centerY + sine),
                                (int) Math.round(centerZ + cosine));
                        case 'z' -> new BlockPos(
                                (int) Math.round(centerX + cosine),
                                (int) Math.round(centerY + sine), z);
                        default -> new BlockPos(
                                (int) Math.round(centerX + cosine), y,
                                (int) Math.round(centerZ + sine));
                    };
                    targets.putIfAbsent(target, state);
                }
            }
        }
        return EzTargets.apply(session, level, targets, visited, "ezcylindrify");
    }

    static EditEngine.Result spherify(CreativeSession session, ServerLevel level,
                                      Selection selection, int radius) {
        final double halfX = selection.sizeX() / 2.0;
        final double halfY = selection.sizeY() / 2.0;
        final double halfZ = selection.sizeZ() / 2.0;
        final double maxDistance = Math.sqrt(halfX * halfX + halfY * halfY + halfZ * halfZ);
        if (maxDistance < 1.0e-6) {
            return EditEngine.Result.EMPTY;
        }
        final double sphereRadius = radius > 0 ? radius
                : Math.max(1.0, Math.max(halfX, Math.max(halfY, halfZ)));
        final double centerX = (selection.minX() + selection.maxX()) / 2.0 + 0.5;
        final double centerY = (selection.minY() + selection.maxY()) / 2.0 + 0.5;
        final double centerZ = (selection.minZ() + selection.maxZ()) / 2.0 + 0.5;
        final Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    if (!EzTargets.solidish(state)) {
                        continue;
                    }
                    double dx = x + 0.5 - centerX;
                    double dy = y + 0.5 - centerY;
                    double dz = z + 0.5 - centerZ;
                    final double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (length < 1.0e-6) {
                        dx = 0.0;
                        dy = 1.0;
                        dz = 0.0;
                    } else {
                        dx /= length;
                        dy /= length;
                        dz /= length;
                    }
                    final double fraction = Math.min(1.0, length / maxDistance);
                    final double distance = sphereRadius * (0.55 + 0.45 * fraction);
                    final BlockPos target = new BlockPos(
                            (int) Math.round(centerX + dx * distance),
                            (int) Math.round(centerY + dy * distance),
                            (int) Math.round(centerZ + dz * distance));
                    targets.putIfAbsent(target, state);
                }
            }
        }
        return EzTargets.apply(session, level, targets, visited, "ezspherify");
    }

    private static char axis(String name) {
        final String value = name == null ? "y" : name.toLowerCase(Locale.ROOT);
        return switch (value) {
            case "x" -> 'x';
            case "z" -> 'z';
            default -> 'y';
        };
    }
}
