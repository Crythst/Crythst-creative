package io.mikaple.crythst.creative.plot;

import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.GameType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Applies the PlotSquared flags that behave like per-player world properties:
 * time, weather, gamemode and flight.
 *
 * <p>Actual per-plot redstone/growth/explosion rules need block-level hooks;
 * those are handled by the protection listeners and future mixins. This
 * service owns the player-state part so it can restore the world values when a
 * player leaves a plot.</p>
 */
public final class PlotFlagRuntime {
    private static final Map<UUID, Applied> APPLIED = new HashMap<>();

    private PlotFlagRuntime() {
    }

    public static void tick(Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            final PlotManager manager = PlotManager.get(player.level());
            final Plot plot = manager.at(player.blockPosition()).orElse(null);
            final Applied previous = APPLIED.get(player.getUUID());
            if (plot == null) {
                if (previous != null) {
                    restore(player, previous);
                    APPLIED.remove(player.getUUID());
                }
                continue;
            }
            final String staticKey = staticKey(player, plot);
            if (previous != null && previous.plotId == plot.id()
                    && previous.dimension.equals(player.level().dimension())) {
                if (!staticKey.equals(previous.staticKey)) {
                    APPLIED.put(player.getUUID(), new Applied(plot.id(),
                            player.level().dimension(), previous.originalMode,
                            previous.originalMayfly, previous.originalFlying, staticKey));
                    applyStatic(player, plot);
                }
                applyDynamic(player, plot);
                continue;
            }
            final Applied base = previous == null
                    ? new Applied(plot.id(), player.level().dimension(), player.gameMode(),
                    player.getAbilities().mayfly, player.getAbilities().flying, staticKey)
                    : new Applied(plot.id(), player.level().dimension(), previous.originalMode,
                    previous.originalMayfly, previous.originalFlying, staticKey);
            APPLIED.put(player.getUUID(), base);
            applyStatic(player, plot);
            applyDynamic(player, plot);
        }
    }

    public static void clear(UUID uuid) {
        APPLIED.remove(uuid);
    }

    public static void clearAll() {
        APPLIED.clear();
    }

    private static String staticKey(ServerPlayer player, Plot plot) {
        final boolean ownerSide = plot.canBuild(player.getUUID(), player.getScoreboardName());
        return plot.flagValue(ownerSide ? "player.gamemode.owner"
                        : "player.gamemode.guest")
                + "|" + plot.flagValue("movement.flight.mode")
                + "|" + (PlotWorld.isPlotWorld(player.level())
                ? PlotWorld.settings().worldGamemode : "default");
    }

    private static void applyStatic(ServerPlayer player, Plot plot) {
        final boolean ownerSide = plot.canBuild(player.getUUID(), player.getScoreboardName());
        String gamemode = plot.flagValue(ownerSide
                ? "player.gamemode.owner" : "player.gamemode.guest");
        if ((gamemode == null || gamemode.equals("default"))
                && PlotWorld.isPlotWorld(player.level())) {
            gamemode = PlotWorld.settings().worldGamemode;
        }
        if (gamemode != null && !gamemode.equals("default")) {
            final GameType type = GameType.byName(gamemode);
            if (type != null) {
                player.setGameMode(type);
            }
        }
        final String flight = plot.flagValue("movement.flight.mode");
        if (flight != null && !flight.equals("default")) {
            final boolean allowed = Boolean.parseBoolean(flight);
            player.getAbilities().mayfly = allowed;
            if (!allowed) {
                player.getAbilities().flying = false;
            }
            player.onUpdateAbilities();
        }
    }

    private static void applyDynamic(ServerPlayer player, Plot plot) {
        final String timeText = plot.flagValue("world.time.value");
        if (timeText != null) {
            try {
                final long time = Long.parseLong(timeText);
                if (time != Long.MIN_VALUE) {
                    sendTime(player, time);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        final String weather = plot.flagValue("world.weather.mode");
        if (weather != null) {
            switch (weather) {
                case "clear" -> sendWeather(player, false, 0.0F, 0.0F);
                case "rain" -> sendWeather(player, true, 1.0F, 0.0F);
                case "reset" -> sendActualWeather(player);
                default -> {
                }
            }
        }
    }

    private static void restore(ServerPlayer player, Applied applied) {
        GameType restoreMode = applied.originalMode;
        if (PlotWorld.isPlotWorld(player.level())) {
            final GameType worldMode = GameType.byName(PlotWorld.settings().worldGamemode);
            if (worldMode != null) {
                restoreMode = worldMode;
            }
        }
        if (restoreMode != null && player.gameMode() != restoreMode) {
            player.setGameMode(restoreMode);
        }
        player.getAbilities().mayfly = applied.originalMayfly;
        player.getAbilities().flying = applied.originalFlying;
        player.onUpdateAbilities();
        sendActualTime(player);
        sendActualWeather(player);
    }

    private static void sendTime(ServerPlayer player, long time) {
        final Holder<WorldClock> clock = player.level().dimensionType().defaultClock().orElse(null);
        if (clock == null) {
            return;
        }
        player.connection.send(new ClientboundSetTimePacket(
                player.level().getGameTime(),
                Map.of(clock, new ClockNetworkState(time, 0.0F, 1.0F))));
    }

    private static void sendActualTime(ServerPlayer player) {
        final Holder<WorldClock> clock = player.level().dimensionType().defaultClock().orElse(null);
        if (clock == null) {
            return;
        }
        final ClockInstance instance = player.level().clockManager().getInstance(clock);
        player.connection.send(new ClientboundSetTimePacket(
                player.level().getGameTime(),
                Map.of(clock, new ClockNetworkState(instance.totalTicks(),
                        instance.partialTick(), instance.rate()))));
    }

    private static void sendWeather(ServerPlayer player, boolean raining, float rain, float thunder) {
        player.connection.send(new ClientboundGameEventPacket(
                raining ? ClientboundGameEventPacket.START_RAINING
                        : ClientboundGameEventPacket.STOP_RAINING, 0.0F));
        player.connection.send(new ClientboundGameEventPacket(
                ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rain));
        player.connection.send(new ClientboundGameEventPacket(
                ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunder));
    }

    private static void sendActualWeather(ServerPlayer player) {
        final boolean raining = player.level().isRaining();
        sendWeather(player, raining, player.level().getRainLevel(1.0F),
                player.level().getThunderLevel(1.0F));
    }

    private record Applied(long plotId,
                           net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                           GameType originalMode, boolean originalMayfly,
                           boolean originalFlying, String staticKey) {
    }
}
