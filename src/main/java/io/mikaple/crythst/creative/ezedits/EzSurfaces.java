package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Simplified but functional {@code //ezsurface} modes. */
final class EzSurfaces {
    private EzSurfaces() {
    }

    static EditEngine.Result apply(CreativeSession session, ServerLevel level,
                                   Selection selection, String mode, BlockPattern pattern,
                                   BlockMask mask, int option) {
        final List<BlockPattern.Entry> entries = pattern.entries();
        if (entries.isEmpty()) {
            return EditEngine.Result.EMPTY;
        }
        final BlockMask.BlockLookup lookup = BlockMask.lookup(level);
        final RandomSource random = level.getRandom();
        final int seed = EzTargets.seed(selection, mode);
        final Map<BlockPos, BlockState> targets = new LinkedHashMap<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    if (!mask.test(lookup, pos, state) || !isSurface(level, pos, state)) {
                        continue;
                    }
                    switch (mode) {
                        case "fuzzify" -> fuzzify(level, selection, pos, pattern, targets,
                                random, option);
                        case "noisify" -> {
                            final double scale = option > 0 ? option : 6.0;
                            final double noise = EzNoise.fbm3(x / scale, y / scale,
                                    z / scale, 3, seed);
                            if (noise > 0.52) {
                                targets.put(pos, pattern.next(random));
                            }
                        }
                        case "voronoify" -> {
                            final double scale = option > 0 ? option : 5.0;
                            final int index = EzNoise.paletteIndex(
                                    EzNoise.voronoiCell3(x / scale, y / scale,
                                            z / scale, seed), entries.size());
                            targets.put(pos, entries.get(index).state());
                        }
                        default -> {
                        }
                    }
                }
            }
        }
        return EzTargets.apply(session, level, targets, visited, "ezsurface " + mode);
    }

    private static void fuzzify(ServerLevel level, Selection selection, BlockPos pos,
                                BlockPattern pattern, Map<BlockPos, BlockState> targets,
                                RandomSource random, int option) {
        final double chance = option > 0 ? Math.min(100, option) / 100.0 : 0.5;
        if (random.nextDouble() >= chance) {
            return;
        }
        final BlockPos above = pos.above();
        if (random.nextBoolean() && selection.contains(above)
                && level.getBlockState(above).isAir()) {
            targets.put(above, pattern.next(random));
        } else {
            targets.put(pos, pattern.next(random));
        }
    }

    private static boolean isSurface(ServerLevel level, BlockPos pos, BlockState state) {
        return EzTargets.solidish(state) && level.getBlockState(pos.above()).isAir();
    }
}
