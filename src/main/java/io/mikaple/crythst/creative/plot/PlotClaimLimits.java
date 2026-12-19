package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

/**
 * Plot claim limit and playtime gate.
 *
 * <p>Players may normally own {@code plotLimit} plots (default 5). Until their
 * total playtime reaches {@code playtimeUnlockHours} (default 20 hours, measured
 * by vanilla's cumulative {@code PLAY_TIME} statistic) they are limited to
 * {@code newPlayerPlotLimit} (default 1). Staff with plot bypass are not
 * limited.</p>
 */
public final class PlotClaimLimits {
    private PlotClaimLimits() {
    }

    public static int limit(ServerPlayer player) {
        if (PlotPermissions.canBypass(player)) {
            return Integer.MAX_VALUE;
        }
        return limitFor(playtimeTicks(player), PlotWorld.settings());
    }

    /** Pure limit calculation, exposed for tests. */
    public static int limitFor(long playtimeTicks, CreativeConfig.PlotWorld settings) {
        final long requiredTicks = Math.max(0L, (long) settings.playtimeUnlockHours * 20L * 3600L);
        if (playtimeTicks >= requiredTicks) {
            return Math.max(1, settings.plotLimit);
        }
        return Math.max(1, Math.min(settings.plotLimit, settings.newPlayerPlotLimit));
    }

    public static long playtimeTicks(ServerPlayer player) {
        final var stat = Stats.CUSTOM.get(Stats.PLAY_TIME);
        return Math.max(0, player.getStats().getValue(stat));
    }

    /** Counts plots owned by the player across every loaded dimension. */
    public static int ownedCount(ServerPlayer player) {
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return PlotManager.get(player.level()).store()
                    .ownedBy(player.getUUID(), player.getScoreboardName()).size();
        }
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            count += PlotManager.get(level).store()
                    .ownedBy(player.getUUID(), player.getScoreboardName()).size();
        }
        return count;
    }

    public static long remainingUnlockTicks(ServerPlayer player) {
        final CreativeConfig.PlotWorld settings = PlotWorld.settings();
        final long requiredTicks = Math.max(0L, (long) settings.playtimeUnlockHours * 20L * 3600L);
        return Math.max(0L, requiredTicks - playtimeTicks(player));
    }
}
