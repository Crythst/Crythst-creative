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
 * <p>Only flags that were actually forced by a plot are restored when the
 * player leaves it. In particular, entering and leaving an ordinary plot must
 * not overwrite the player's current flight state; that was causing flight to
 * reset when crossing a plot road or an unclaimed cell.</p>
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

            // Crossing a boundary first restores only the state the previous
            // plot actually forced; unforced flight/gamemode are left alone.
            if (previous != null && (previous.plotId != plot.id()
                    || !previous.dimension.equals(player.level().dimension()))) {
                restore(player, previous);
                APPLIED.remove(player.getUUID());
            }

            final String staticKey = staticKey(player, plot);
            final Applied current = APPLIED.get(player.getUUID());
            if (current != null) {
                if (!staticKey.equals(current.staticKey)) {
                    restore(player, current);
                    APPLIED.remove(player.getUUID());
                } else {
                    applyDynamic(player, plot);
                    continue;
                }
            }

            final Applied base = new Applied(plot.id(), player.level().dimension(),
                    player.gameMode(), player.getAbilities().mayfly,
                    player.getAbilities().flying, false, false, staticKey);
            APPLIED.put(player.getUUID(), base);
            final StaticResult result = applyStatic(player, plot);
            APPLIED.put(player.getUUID(), base.withForced(
                    result.gamemodeForced(), result.flightForced()));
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
        // With bypass enabled (the default) the plot gamemode applies on entry
        // only, so flag edits do not re-lock players already inside.
        final String gamemodeKey = PlotPlayerRuntime.gamemodeBypass(player)
                ? "entry"
                : plot.flagValue(ownerSide ? "player.gamemode.owner"
                : "player.gamemode.guest");
        return gamemodeKey
                + "|" + plot.flagValue("movement.flight.mode")
                + "|" + (PlotWorld.isPlotWorld(player.level())
                ? PlotWorld.settings().worldGamemode : "default")
                + "|" + PlotPermissions.canBypass(player);
    }

    private static StaticResult applyStatic(ServerPlayer player, Plot plot) {
        if (PlotPermissions.canBypass(player)) {
            return new StaticResult(false, false);
        }
        final boolean ownerSide = plot.canBuild(player.getUUID(), player.getScoreboardName());
        String gamemode = plot.flagValue(ownerSide
                ? "player.gamemode.owner" : "player.gamemode.guest");
        if ((gamemode == null || gamemode.equals("default"))
                && PlotWorld.isPlotWorld(player.level())) {
            gamemode = PlotWorld.settings().worldGamemode;
        }
        boolean gamemodeForced = false;
        if (gamemode != null && !gamemode.equals("default")) {
            final GameType type = GameType.byName(gamemode);
            if (type != null) {
                gamemodeForced = true;
                if (player.gameMode() != type) {
                    player.setGameMode(type);
                }
            }
        }

        final String flight = plot.flagValue("movement.flight.mode");
        boolean flightForced = false;
        if (flight != null && !flight.equals("default")) {
            flightForced = true;
            final boolean allowed = Boolean.parseBoolean(flight);
            if (player.getAbilities().mayfly != allowed
                    || (!allowed && player.getAbilities().flying)) {
                player.getAbilities().mayfly = allowed;
                if (!allowed) {
                    player.getAbilities().flying = false;
                }
                player.onUpdateAbilities();
            }
        }
        return new StaticResult(gamemodeForced, flightForced);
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
        if (applied.gamemodeForced && applied.originalMode != null
                && player.gameMode() != applied.originalMode) {
            player.setGameMode(applied.originalMode);
        }
        if (applied.flightForced) {
            player.getAbilities().mayfly = applied.originalMayfly;
            player.getAbilities().flying = applied.originalFlying;
            player.onUpdateAbilities();
        }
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

    private record StaticResult(boolean gamemodeForced, boolean flightForced) {
    }

    private record Applied(long plotId,
                           net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                           GameType originalMode, boolean originalMayfly,
                           boolean originalFlying, boolean gamemodeForced,
                           boolean flightForced, String staticKey) {
        Applied withForced(boolean gamemode, boolean flight) {
            return new Applied(plotId, dimension, originalMode, originalMayfly,
                    originalFlying, gamemode, flight, staticKey);
        }
    }
}
