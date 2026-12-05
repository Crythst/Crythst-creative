package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.api.world.WorldEditOptions;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.plot.tick.PlotTickRegions;
import io.mikaple.crythst.integration.minecraft.world.WorldEditor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * PlotSquared-style merging and unmerging of adjacent plot cells.
 *
 * <p>A merge unions the bounds of connected, same-owner cells, copies members
 * and flags from the absorbed plots, removes the plots and replaces the wall
 * and road strip between them with ordinary plot floor. Unmerge splits the
 * stored bounds back into the original cells and restores the road/wall grid.
 * The original cell list is persisted on the plot so a restart keeps the
 * unmerge information.</p>
 */
public final class PlotMergeService {
    private static final int MAX_REPAIR_BLOCKS = 1_000_000;

    private PlotMergeService() {
    }

    public record MergeResult(Plot plot, int absorbedPlots, RegionBounds bounds,
                              long changedBlocks) {
    }

    public record UnmergeResult(List<Plot> plots, long changedBlocks) {
    }

    /**
     * Merges {@code plot} with adjacent same-owner plots.
     *
     * @param direction {@code all}, {@code north}, {@code south}, {@code east}
     *                  or {@code west} (single-letter forms are accepted)
     */
    public static MergeResult merge(ServerLevel level, PlotManager manager, Plot plot,
                                    String direction) {
        if (!PlotWorld.isPlotWorld(level)) {
            throw new IllegalArgumentException("Plot merging only works in the plot world");
        }
        final String requested = direction == null ? "all"
                : direction.trim().toLowerCase(Locale.ROOT);
        final boolean all = requested.isEmpty() || requested.equals("all");
        final int[] step = all ? null : directionStep(requested);

        final List<PlotWorld.Cell> ownCells = cellsOf(plot);
        final Map<Long, Plot> targets = new LinkedHashMap<>();
        if (all) {
            collectConnectedTargets(manager, plot, ownCells, targets);
        } else {
            collectDirectionalTargets(manager, plot, ownCells, step[0], step[1], targets);
        }
        if (targets.isEmpty()) {
            throw new IllegalArgumentException(all
                    ? "No connected plots owned by you can be merged"
                    : "There is no adjacent plot owned by you to the " + requested);
        }

        final Set<Plot.CellRef> mergedCells = new LinkedHashSet<>();
        for (PlotWorld.Cell cell : ownCells) {
            mergedCells.add(new Plot.CellRef(cell.x(), cell.z()));
        }
        RegionBounds union = plot.bounds();
        for (Plot target : targets.values()) {
            for (PlotWorld.Cell cell : cellsOf(target)) {
                mergedCells.add(new Plot.CellRef(cell.x(), cell.z()));
            }
            union = union.expandToInclude(target.bounds());
        }

        for (Plot target : targets.values()) {
            plot.absorb(target);
            PlotTickRegions.remove(level, target);
            manager.delete(target.id());
        }

        plot.setBounds(union);
        final List<Plot.CellRef> ordered = new ArrayList<>(mergedCells);
        ordered.sort(Comparator.comparingInt(Plot.CellRef::x).thenComparingInt(Plot.CellRef::z));
        plot.setMergedCells(ordered);
        manager.changed();
        PlotTickRegions.sync(level, plot);

        final long changed = repairMergedTerrain(level, union);
        return new MergeResult(plot, targets.size(), union, changed);
    }

    /** Splits a merged plot back into the original grid cells. */
    public static UnmergeResult unmerge(ServerLevel level, PlotManager manager, Plot plot) {
        if (!PlotWorld.isPlotWorld(level)) {
            throw new IllegalArgumentException("Plot unmerging only works in the plot world");
        }
        final List<PlotWorld.Cell> cells = cellsOf(plot);
        if (cells.size() <= 1) {
            throw new IllegalArgumentException("This plot is not merged");
        }
        final RegionBounds expected = boundsOf(cells);
        if (!sameHorizontalBounds(expected, plot.bounds())) {
            throw new IllegalArgumentException(
                    "Plot bounds no longer match the plot grid; cannot unmerge");
        }

        // Keep the current plot id for the cell the plot's centre falls in, so
        // /plot info at the centre still reports the same id after an unmerge.
        final PlotWorld.Cell centreCell = PlotWorld.cellAt(
                plot.bounds().west() + (plot.bounds().east() - plot.bounds().west()) / 2,
                plot.bounds().north() + (plot.bounds().south() - plot.bounds().north()) / 2);
        final List<PlotWorld.Cell> ordered = new ArrayList<>(cells);
        ordered.sort(Comparator
                .comparingInt((PlotWorld.Cell cell) ->
                        cell.x() == centreCell.x() && cell.z() == centreCell.z() ? 0 : 1)
                .thenComparingInt(PlotWorld.Cell::x)
                .thenComparingInt(PlotWorld.Cell::z));

        final PlotWorld.Cell mainCell = ordered.getFirst();
        plot.setBounds(PlotWorld.bounds(mainCell));
        plot.setMergedCells(List.of());

        final List<Plot> plots = new ArrayList<>();
        plots.add(plot);
        for (int i = 1; i < ordered.size(); i++) {
            final PlotWorld.Cell cell = ordered.get(i);
            final Plot split = manager.store().create(level.dimension(),
                    PlotWorld.bounds(cell), plot.owner(), plot.ownerName());
            plot.copyMetadataTo(split);
            plots.add(split);
        }

        manager.changed();
        for (Plot split : plots) {
            PlotTickRegions.sync(level, split);
        }
        final long changed = repairUnmergedTerrain(level, ordered);
        return new UnmergeResult(List.copyOf(plots), changed);
    }

    private static void collectConnectedTargets(PlotManager manager, Plot plot,
                                                List<PlotWorld.Cell> start,
                                                Map<Long, Plot> targets) {
        final Deque<PlotWorld.Cell> queue = new ArrayDeque<>(start);
        final Set<Long> seenCells = new LinkedHashSet<>();
        for (PlotWorld.Cell cell : start) {
            seenCells.add(cellKey(cell.x(), cell.z()));
        }
        while (!queue.isEmpty()) {
            final PlotWorld.Cell cell = queue.removeFirst();
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                final int x = cell.x() + step[0];
                final int z = cell.z() + step[1];
                if (!seenCells.add(cellKey(x, z))) {
                    continue;
                }
                final Plot other = plotAtCell(manager, x, z);
                if (other == null || other.id() == plot.id()
                        || targets.containsKey(other.id()) || !sameOwner(plot, other)) {
                    continue;
                }
                targets.put(other.id(), other);
                queue.addAll(cellsOf(other));
            }
        }
    }

    private static void collectDirectionalTargets(PlotManager manager, Plot plot,
                                                  List<PlotWorld.Cell> start, int stepX, int stepZ,
                                                  Map<Long, Plot> targets) {
        for (PlotWorld.Cell cell : start) {
            final Plot other = plotAtCell(manager, cell.x() + stepX, cell.z() + stepZ);
            if (other == null || other.id() == plot.id() || !sameOwner(plot, other)) {
                continue;
            }
            targets.put(other.id(), other);
        }
    }

    private static int[] directionStep(String direction) {
        return switch (direction) {
            case "n", "north", "northward" -> new int[]{0, -1};
            case "s", "south", "southward" -> new int[]{0, 1};
            case "e", "east", "eastward" -> new int[]{1, 0};
            case "w", "west", "westward" -> new int[]{-1, 0};
            default -> throw new IllegalArgumentException(
                    "Unknown merge direction: " + direction
                            + " (use all, north, south, east or west)");
        };
    }

    private static boolean sameOwner(Plot first, Plot second) {
        if (first.owner().equals(second.owner())) {
            return true;
        }
        final String firstName = first.ownerName();
        final String secondName = second.ownerName();
        return firstName != null && secondName != null
                && !firstName.isBlank() && firstName.equalsIgnoreCase(secondName);
    }

    private static Plot plotAtCell(PlotManager manager, int cellX, int cellZ) {
        final PlotWorld.Cell cell = new PlotWorld.Cell(cellX, cellZ, false);
        final BlockPos center = PlotWorld.home(cell);
        return manager.at(center.getX(), center.getZ()).orElse(null);
    }

    /** Original cells of a plot, from persisted merge data or derived from bounds. */
    public static List<PlotWorld.Cell> cellsOf(Plot plot) {
        final List<Plot.CellRef> stored = plot.mergedCells();
        if (!stored.isEmpty()) {
            final List<PlotWorld.Cell> cells = new ArrayList<>(stored.size());
            for (Plot.CellRef cell : stored) {
                cells.add(new PlotWorld.Cell(cell.x(), cell.z(), false));
            }
            return cells;
        }
        final RegionBounds bounds = plot.bounds();
        final PlotWorld.Cell first = PlotWorld.cellAt(bounds.west(), bounds.north());
        final PlotWorld.Cell last = PlotWorld.cellAt(bounds.east(), bounds.south());
        final List<PlotWorld.Cell> cells = new ArrayList<>();
        for (int x = Math.min(first.x(), last.x()); x <= Math.max(first.x(), last.x()); x++) {
            for (int z = Math.min(first.z(), last.z()); z <= Math.max(first.z(), last.z()); z++) {
                cells.add(new PlotWorld.Cell(x, z, false));
            }
        }
        return cells;
    }

    private static RegionBounds boundsOf(List<PlotWorld.Cell> cells) {
        RegionBounds bounds = null;
        for (PlotWorld.Cell cell : cells) {
            final RegionBounds cellBounds = PlotWorld.bounds(cell);
            bounds = bounds == null ? cellBounds : bounds.expandToInclude(cellBounds);
        }
        return bounds;
    }

    private static boolean sameHorizontalBounds(RegionBounds first, RegionBounds second) {
        return first.west() == second.west() && first.north() == second.north()
                && first.east() == second.east() && first.south() == second.south();
    }

    private static long cellKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** Removes the wall/road strip between merged cells and redraws the outer wall. */
    private static long repairMergedTerrain(ServerLevel level, RegionBounds union) {
        final CreativeConfig.PlotWorld settings = PlotWorld.settings();
        final BlockState floor = PlotWorld.blockState(settings.plotFloorBlock);
        final BlockState filling = PlotWorld.blockState(settings.plotFillingBlock);
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockState claimedWall = PlotWorld.blockState(settings.claimedWallBlock);
        final int airTop = Math.max(settings.wallHeight, settings.plotHeight) + 2;
        final int floorStart = Math.min(settings.roadHeight, settings.plotHeight);

        final List<BlockChange> changes = new ArrayList<>();
        for (int x = union.west(); x <= union.east(); x++) {
            for (int z = union.north(); z <= union.south(); z++) {
                if (PlotWorld.kindAtWorld(x, z, settings) == PlotWorld.Kind.PLOT) {
                    continue;
                }
                for (int y = floorStart; y < settings.plotHeight; y++) {
                    changes.add(BlockChange.of(new BlockPos(x, y, z), filling));
                }
                changes.add(BlockChange.of(new BlockPos(x, settings.plotHeight, z), floor));
                for (int y = settings.plotHeight + 1; y <= airTop; y++) {
                    changes.add(BlockChange.of(new BlockPos(x, y, z), air));
                }
                if (changes.size() >= MAX_REPAIR_BLOCKS) {
                    break;
                }
            }
        }
        for (BlockPos pos : PlotWorld.wallTopPositions(union, settings)) {
            changes.add(BlockChange.of(pos, claimedWall));
            if (changes.size() >= MAX_REPAIR_BLOCKS) {
                break;
            }
        }
        return apply(level, changes);
    }

    /** Rebuilds the road and wall grid that was removed by a merge. */
    private static long repairUnmergedTerrain(ServerLevel level, List<PlotWorld.Cell> cells) {
        final CreativeConfig.PlotWorld settings = PlotWorld.settings();
        final RegionBounds union = boundsOf(cells);
        final BlockState wallFilling = PlotWorld.blockState(settings.wallFillingBlock);
        final BlockState wallBlock = PlotWorld.blockState(settings.wallBlock);
        final BlockState road = PlotWorld.blockState(settings.roadBlock);
        final BlockState air = Blocks.AIR.defaultBlockState();
        final int airTop = Math.max(settings.wallHeight, settings.plotHeight) + 2;
        final int fillStart = Math.min(settings.roadHeight, settings.plotHeight);

        final List<BlockChange> changes = new ArrayList<>();
        for (int x = union.west() - 1; x <= union.east() + 1; x++) {
            for (int z = union.north() - 1; z <= union.south() + 1; z++) {
                final PlotWorld.Kind kind = PlotWorld.kindAtWorld(x, z, settings);
                if (kind == PlotWorld.Kind.PLOT) {
                    continue;
                }
                if (kind == PlotWorld.Kind.ROAD) {
                    changes.add(BlockChange.of(
                            new BlockPos(x, settings.roadHeight, z), road));
                    for (int y = settings.roadHeight + 1; y <= airTop; y++) {
                        changes.add(BlockChange.of(new BlockPos(x, y, z), air));
                    }
                } else {
                    for (int y = fillStart; y <= settings.wallHeight; y++) {
                        changes.add(BlockChange.of(new BlockPos(x, y, z), wallFilling));
                    }
                    changes.add(BlockChange.of(
                            new BlockPos(x, settings.wallHeight + 1, z), wallBlock));
                }
                if (changes.size() >= MAX_REPAIR_BLOCKS) {
                    break;
                }
            }
        }
        final BlockState claimedWall = PlotWorld.blockState(settings.claimedWallBlock);
        for (PlotWorld.Cell cell : cells) {
            for (BlockPos pos : PlotWorld.wallTopPositions(PlotWorld.bounds(cell), settings)) {
                changes.add(BlockChange.of(pos, claimedWall));
                if (changes.size() >= MAX_REPAIR_BLOCKS) {
                    break;
                }
            }
        }
        return apply(level, changes);
    }

    private static long apply(ServerLevel level, List<BlockChange> changes) {
        if (changes.isEmpty()) {
            return 0L;
        }
        return PlotInfrastructureGuard.bypass(() -> new WorldEditor(level,
                WorldEditOptions.defaults()).apply(changes).changed());
    }
}
