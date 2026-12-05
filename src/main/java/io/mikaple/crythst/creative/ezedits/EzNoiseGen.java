package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Procedural fill helpers for {@code //eznoisegen}. */
final class EzNoiseGen {
    private static final int MAX_BLOCKS = 1_000_000;

    private EzNoiseGen() {
    }

    static EditEngine.Result terrain(CreativeSession session, ServerLevel level,
                                     Selection selection, BlockPattern pattern,
                                     int height, int scale, boolean advanced) {
        final int base = selection.minY();
        final int max = height > 0
                ? Math.min(selection.maxY(), base + height - 1)
                : selection.maxY();
        final int span = Math.max(0, max - base);
        final double resolution = scale > 0 ? scale
                : Math.max(8.0, Math.min(selection.sizeX(), selection.sizeZ()) / 2.0);
        final int seed = EzTargets.seed(selection, advanced ? "advanced" : "terrain");
        final List<BlockPos> positions = new ArrayList<>();
        outer:
        for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
            for (int x = selection.minX(); x <= selection.maxX(); x++) {
                final double broad = EzNoise.fbm2(x / resolution, z / resolution, 4, seed);
                final double detail = EzNoise.fbm2(x / (resolution * 0.35),
                        z / (resolution * 0.35), 3, seed + 11);
                double wave = 0.65 * broad + 0.35 * detail;
                if (advanced) {
                    // Ridged component gives cliffs and plateaus instead of soft dunes.
                    wave = 0.5 * wave + 0.5 * (1.0 - Math.abs(wave * 2.0 - 1.0));
                }
                final double fraction = Math.max(0.0, Math.min(1.0, wave));
                int top = base + (int) Math.round(span * fraction);
                if (advanced) {
                    top = Math.min(max, Math.max(base + 2, top));
                }
                for (int y = base; y <= top; y++) {
                    if (advanced && y > base && y < top) {
                        final double cave = EzNoise.fbm3(x / (resolution * 0.45),
                                y / (resolution * 0.65), z / (resolution * 0.45),
                                3, seed + 29);
                        if (cave > 0.63) {
                            continue;
                        }
                    }
                    positions.add(new BlockPos(x, y, z));
                    if (positions.size() >= MAX_BLOCKS) {
                        break outer;
                    }
                }
            }
        }
        return EditEngine.applyPositions(session, level, positions, pattern, null,
                MAX_BLOCKS, "eznoisegen " + (advanced ? "advanced" : "terrain"));
    }
}
