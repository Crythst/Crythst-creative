package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Two-point Bezier stroke used by {@code //ezspline}. */
final class EzSpline {
    private static final int MAX_BLOCKS = 1_000_000;

    private EzSpline() {
    }

    static EditEngine.Result apply(CreativeSession session, ServerLevel level,
                                   Selection selection, BlockPattern pattern,
                                   int width, double curve) {
        final BlockPos start = selection.first();
        final BlockPos end = selection.second();
        final double dx = end.getX() - start.getX();
        final double dy = end.getY() - start.getY();
        final double dz = end.getZ() - start.getZ();
        final double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        final Set<BlockPos> positions = new LinkedHashSet<>();
        if (length < 1.0e-6) {
            addBrush(positions, start.getX(), start.getY(), start.getZ(), width);
        } else {
            final double dirX = dx / length;
            final double dirY = dy / length;
            final double dirZ = dz / length;
            final double refX = Math.abs(dirY) > 0.95 ? 1.0 : 0.0;
            final double refY = Math.abs(dirY) > 0.95 ? 0.0 : 1.0;
            double perpX = dirY * 0.0 - dirZ * refY;
            double perpY = dirZ * refX - dirX * 0.0;
            double perpZ = dirX * refY - dirY * refX;
            final double perpLength = Math.sqrt(perpX * perpX + perpY * perpY
                    + perpZ * perpZ);
            if (perpLength < 1.0e-6) {
                perpX = 1.0;
                perpY = 0.0;
                perpZ = 0.0;
            } else {
                perpX /= perpLength;
                perpY /= perpLength;
                perpZ /= perpLength;
            }
            final double controlX = (start.getX() + end.getX()) / 2.0
                    + perpX * length * curve;
            final double controlY = (start.getY() + end.getY()) / 2.0
                    + perpY * length * curve;
            final double controlZ = (start.getZ() + end.getZ()) / 2.0
                    + perpZ * length * curve;
            final int steps = Math.max(8, (int) Math.min(8192,
                    Math.round(length * 4.0)));
            for (int step = 0; step <= steps; step++) {
                final double t = (double) step / steps;
                final double inverse = 1.0 - t;
                final double x = inverse * inverse * start.getX()
                        + 2.0 * inverse * t * controlX + t * t * end.getX();
                final double y = inverse * inverse * start.getY()
                        + 2.0 * inverse * t * controlY + t * t * end.getY();
                final double z = inverse * inverse * start.getZ()
                        + 2.0 * inverse * t * controlZ + t * t * end.getZ();
                addBrush(positions, (int) Math.round(x), (int) Math.round(y),
                        (int) Math.round(z), width);
                if (positions.size() >= MAX_BLOCKS) {
                    break;
                }
            }
        }
        final List<BlockPos> ordered = new ArrayList<>(positions);
        return EditEngine.applyPositions(session, level, ordered, pattern, null,
                MAX_BLOCKS, "ezspline");
    }

    private static void addBrush(Set<BlockPos> positions, int x, int y, int z,
                                 int width) {
        if (width <= 0) {
            positions.add(new BlockPos(x, y, z));
            return;
        }
        final int radius = Math.min(64, width);
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                        positions.add(new BlockPos(x + dx, y + dy, z + dz));
                    }
                }
            }
        }
    }
}
