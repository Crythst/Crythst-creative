package io.mikaple.crythst.creative.core.edit;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.api.world.WorldEditOptions;
import io.mikaple.crythst.api.world.WorldEditResult;
import io.mikaple.crythst.creative.core.compat.LedgerCompat;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.history.HistoryChange;
import io.mikaple.crythst.creative.core.history.HistoryEntry;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.NewPlayerCooldown;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotInfrastructureGuard;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import io.mikaple.crythst.creative.plot.PlotWorld;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.integration.minecraft.world.WorldEditor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Single write path for every creative feature.
 *
 * <p>Commands and brushes only produce positions plus a pattern/mask. This
 * class captures before/after state, delegates the actual writes to Crythst's
 * {@link WorldEditor} (and therefore to the active
 * {@code WorldEditBackend}), and records one undo entry. No module may call
 * {@code ServerLevel#setBlock} for bulk edits.</p>
 */
public final class EditEngine {
    private EditEngine() {
    }

    /** Statistics surfaced to commands. */
    public record Result(long changed, long visited, long skipped, boolean limited,
                         long elapsedNanos) {
        public static final Result EMPTY = new Result(0, 0, 0, false, 0);

        public static Result from(WorldEditResult result, long skipped, long visited) {
            return new Result(result.changed(), visited, skipped + result.skipped(),
                    result.limitReached(), result.elapsedNanos());
        }

        public String summary() {
            return "changed=" + changed + " visited=" + visited + " skipped=" + skipped
                    + (limited ? " limit-reached" : "")
                    + String.format(java.util.Locale.ROOT, " (%.2fms)", elapsedNanos / 1_000_000.0);
        }
    }

    /** Applies a pattern to every accepted position, recording undo data. */
    public static Result applyPositions(CreativeSession session, ServerLevel level,
                                        Iterable<BlockPos> positions, BlockPattern pattern,
                                        @Nullable BlockMask mask, int maxBlocks,
                                        String description) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(positions, "positions");
        Objects.requireNonNull(pattern, "pattern");
        if (restricted(session, level)) {
            return Result.EMPTY;
        }
        final int effectiveMax = Math.min(maxBlocks, session.blockLimit());
        final List<BlockChange> changes = new ArrayList<>();
        final List<HistoryChange> history = new ArrayList<>();
        final LongOpenHashSet seen = new LongOpenHashSet();
        long skipped = 0;
        long visited = 0;
        boolean limited = false;

        for (BlockPos raw : positions) {
            if (raw == null) {
                continue;
            }
            if (visited >= effectiveMax) {
                limited = true;
                break;
            }
            final BlockPos pos = raw.immutable();
            if (!seen.add(pos.asLong())) {
                continue;
            }
            if (!worldEditAllowed(session, level, pos)) {
                skipped++;
                continue;
            }
            visited++;
            if (level.isOutsideBuildHeight(pos)) {
                skipped++;
                continue;
            }
            final BlockState current = level.getBlockState(pos);
            if (mask != null && !mask.test(BlockMask.lookup(level), pos, current)) {
                skipped++;
                continue;
            }
            final BlockState next = pattern.next(level.getRandom());
            if (current.equals(next)) {
                skipped++;
                continue;
            }
            final CompoundTag beforeEntity = captureBlockEntity(level, pos, current);
            changes.add(new BlockChange(pos, next, null, current));
            history.add(new HistoryChange(pos, current, beforeEntity, next, null));
        }

        if (changes.isEmpty()) {
            return new Result(0, visited, skipped, limited, 0);
        }
        final WorldEditResult result = PlotInfrastructureGuard.bypass(
                () -> new WorldEditor(level, WorldEditOptions.defaults()).apply(changes));
        if (result.changed() > 0) {
            logToLedger(session, level, history);
            if (!session.fastMode()) {
                session.record(new HistoryEntry(level.dimension(), description, history));
            }
        }
        return Result.from(result, skipped, visited);
    }

    /** Applies explicit changes (clipboard paste etc.) and records undo data. */
    public static Result applyChanges(CreativeSession session, ServerLevel level,
                                      List<BlockChange> requested, long visited,
                                      long skipped, boolean limited, String description) {
        return applyChanges(session, level, requested, visited, skipped, limited, description,
                WorldEditOptions.defaults());
    }

    /** Variant with explicit backend options (for example Axiom neighbor updates). */
    public static Result applyChanges(CreativeSession session, ServerLevel level,
                                      List<BlockChange> requested, long visited,
                                      long skipped, boolean limited, String description,
                                      WorldEditOptions options) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(requested, "requested");
        if (restricted(session, level)) {
            return Result.EMPTY;
        }
        if (requested.isEmpty()) {
            return new Result(0, visited, skipped, limited, 0);
        }
        final List<HistoryChange> history = new ArrayList<>(requested.size());
        final List<BlockChange> allowed = new ArrayList<>(requested.size());
        for (BlockChange change : requested) {
            final BlockPos pos = change.pos();
            if (!worldEditAllowed(session, level, pos)) {
                skipped++;
                continue;
            }
            allowed.add(change);
            final BlockState current = level.getBlockState(pos);
            final CompoundTag before = captureBlockEntity(level, pos, current);
            history.add(new HistoryChange(pos, current, before, change.state(),
                    change.blockEntityData()));
        }
        final WorldEditResult result = PlotInfrastructureGuard.bypass(
                () -> new WorldEditor(level, options).apply(allowed));
        if (result.changed() > 0) {
            logToLedger(session, level, history);
            if (!session.fastMode()) {
                session.record(new HistoryEntry(level.dimension(), description, history));
            }
        }
        return Result.from(result, skipped, visited);
    }

    /** Undoes one entry using its stored before values. */
    public static Result undo(CreativeSession session, ServerLevel level, HistoryEntry entry) {
        final List<BlockChange> changes = new ArrayList<>(entry.changes().size());
        for (HistoryChange change : entry.changes()) {
            changes.add(new BlockChange(change.pos(), change.before(),
                    change.beforeBlockEntity(), change.after()));
        }
        return applyHistory(session, level, changes);
    }

    /** Redoes one entry using its stored after values. */
    public static Result redo(CreativeSession session, ServerLevel level, HistoryEntry entry) {
        final List<BlockChange> changes = new ArrayList<>(entry.changes().size());
        for (HistoryChange change : entry.changes()) {
            changes.add(new BlockChange(change.pos(), change.after(),
                    change.afterBlockEntity(), change.before()));
        }
        return applyHistory(session, level, changes);
    }

    private static Result applyHistory(CreativeSession session, ServerLevel level,
                                       List<BlockChange> changes) {
        if (changes.isEmpty() || restricted(session, level)) {
            return Result.EMPTY;
        }
        final List<HistoryChange> history = new ArrayList<>(changes.size());
        for (BlockChange change : changes) {
            final BlockState current = level.getBlockState(change.pos());
            history.add(new HistoryChange(change.pos(), current,
                    captureBlockEntity(level, change.pos(), current),
                    change.state(), change.blockEntityData()));
        }
        final WorldEditResult result = PlotInfrastructureGuard.bypass(
                () -> new WorldEditor(level, WorldEditOptions.defaults()).apply(changes));
        if (result.changed() > 0) {
            logToLedger(session, level, history);
        }
        return new Result(result.changed(), changes.size(), 0,
                result.limitReached(), result.elapsedNanos());
    }

    private static void logToLedger(CreativeSession session, ServerLevel level,
                                   List<HistoryChange> history) {
        if (session == null || history.isEmpty() || !CreativeConfigs.get().ledgerLogging
                || !LedgerCompat.available()) {
            return;
        }
        final ServerPlayer player = level.getServer() == null ? null
                : level.getServer().getPlayerList().getPlayer(session.playerId());
        LedgerCompat.logBlockChanges(level, player, history);
    }

    private static boolean restricted(CreativeSession session, ServerLevel level) {
        if (session == null || level.getServer() == null) {
            return false;
        }
        final ServerPlayer player = level.getServer().getPlayerList()
                .getPlayer(session.playerId());
        return player != null && NewPlayerCooldown.restrictedIn(player, level.dimension());
    }

    private static boolean worldEditAllowed(CreativeSession session, ServerLevel level,
                                            BlockPos pos) {
        final ServerPlayer player = level.getServer() == null ? null
                : level.getServer().getPlayerList().getPlayer(session.playerId());
        final String name = player == null ? "" : player.getScoreboardName();
        if (player != null && NewPlayerCooldown.restrictedIn(player, level.dimension())) {
            return false;
        }
        if (player != null && PlotPermissions.canBypass(player)) {
            return true;
        }
        final Plot plot = PlotManager.get(level).at(pos).orElse(null);
        if (plot == null) {
            return !PlotWorld.isPlotWorld(level);
        }
        return plot.booleanFlag("world.worldedit.allow")
                && plot.canBuild(session.playerId(), name);
    }

    private static @Nullable CompoundTag captureBlockEntity(ServerLevel level, BlockPos pos,
                                                             BlockState state) {
        if (!state.hasBlockEntity()) {
            return null;
        }
        final BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? null : entity.saveWithFullMetadata(level.registryAccess());
    }
}
