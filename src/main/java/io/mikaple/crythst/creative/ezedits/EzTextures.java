package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Simplified but functional {@code //eztexture} modes. */
final class EzTextures {
    private EzTextures() {
    }

    static EditEngine.Result apply(CreativeSession session, ServerLevel level,
                                   Selection selection, String mode, BlockMask mask,
                                   BlockPattern palette, int option) {
        final List<BlockPattern.Entry> entries = palette.entries();
        if (entries.isEmpty()) {
            return EditEngine.Result.EMPTY;
        }
        final BlockMask.BlockLookup lookup = BlockMask.lookup(level);
        final RandomSource random = level.getRandom();
        final int seed = EzTargets.seed(selection, mode);
        final double scale = option > 0 ? option : defaultScale(mode);
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    if (!mask.test(lookup, pos, state)) {
                        continue;
                    }
                    final BlockState target = switch (mode) {
                        case "blend" -> blend(level, pos, entries, random);
                        case "ambient" -> entries.get(EzNoise.paletteIndex(
                                ambient(level, pos), entries.size())).state();
                        case "blocklight" -> entries.get(EzNoise.paletteIndex(
                                Math.min(15, Math.max(0,
                                        level.getBrightness(LightLayer.BLOCK, pos))) / 15.0,
                                entries.size())).state();
                        case "cells" -> entries.get(EzNoise.paletteIndex(
                                EzNoise.cellHash(x, y, z, scale, seed),
                                entries.size())).state();
                        case "curvature" -> entries.get(EzNoise.paletteIndex(
                                curvature(level, pos), entries.size())).state();
                        case "noise" -> entries.get(EzNoise.paletteIndex(
                                EzNoise.fbm3(x / scale, y / scale, z / scale, 3, seed),
                                entries.size())).state();
                        default -> null;
                    };
                    if (target != null && !target.equals(state)) {
                        changes.add(new BlockChange(pos, target, null, state));
                    }
                }
            }
        }
        return EditEngine.applyChanges(session, level, changes, visited, 0, false,
                "eztexture " + mode);
    }

    private static double defaultScale(String mode) {
        return switch (mode) {
            case "cells" -> 6.0;
            case "noise" -> 8.0;
            default -> 4.0;
        };
    }

    /**
     * Picks the palette entry that already dominates the six direct neighbours,
     * which makes a palette follow the local material mix instead of adding
     * unrelated speckle.
     */
    private static BlockState blend(ServerLevel level, BlockPos pos,
                                    List<BlockPattern.Entry> entries,
                                    RandomSource random) {
        int best = 0;
        final List<BlockPattern.Entry> ties = new ArrayList<>();
        for (BlockPattern.Entry entry : entries) {
            int count = 0;
            for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                final BlockState neighbour = level.getBlockState(pos.relative(direction));
                if (!neighbour.isAir()
                        && neighbour.getBlock() == entry.state().getBlock()) {
                    count++;
                }
            }
            if (count > best) {
                best = count;
                ties.clear();
                ties.add(entry);
            } else if (count == best && count > 0) {
                ties.add(entry);
            }
        }
        if (ties.isEmpty()) {
            return entries.get(random.nextInt(entries.size())).state();
        }
        return ties.get(random.nextInt(ties.size())).state();
    }

    /** Fraction of the six direct neighbours that are open. */
    private static double ambient(ServerLevel level, BlockPos pos) {
        int open = 0;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            if (level.getBlockState(pos.relative(direction)).isAir()) {
                open++;
            }
        }
        return open / 6.0;
    }

    /** Simplified surface curvature from direct-neighbour occupancy differences. */
    private static double curvature(ServerLevel level, BlockPos pos) {
        final int above = EzTargets.solidish(level.getBlockState(pos.above())) ? 1 : 0;
        final int below = EzTargets.solidish(level.getBlockState(pos.below())) ? 1 : 0;
        final int north = EzTargets.solidish(level.getBlockState(pos.north())) ? 1 : 0;
        final int south = EzTargets.solidish(level.getBlockState(pos.south())) ? 1 : 0;
        final int east = EzTargets.solidish(level.getBlockState(pos.east())) ? 1 : 0;
        final int west = EzTargets.solidish(level.getBlockState(pos.west())) ? 1 : 0;
        return (Math.abs(above - below) + Math.abs(north - south) + Math.abs(east - west))
                / 3.0;
    }
}
