package io.mikaple.crythst.creative.core.display;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Shared placeholder formatting for TAB header/footer and the server MOTD. */
public final class ServerDisplay {
    private ServerDisplay() {
    }

    public static Component header(CreativeConfig config, MinecraftServer server,
                                   ServerPlayer player) {
        return LegacyText.parseLines(config.tabHeader, placeholders(server, player));
    }

    public static Component footer(CreativeConfig config, MinecraftServer server,
                                   ServerPlayer player) {
        return LegacyText.parseLines(config.tabFooter, placeholders(server, player));
    }

    public static Component motd(CreativeConfig config, MinecraftServer server) {
        return LegacyText.parseLines(config.motd, placeholders(server, null));
    }

    public static Map<String, String> placeholders(MinecraftServer server,
                                                   ServerPlayer player) {
        final Map<String, String> values = new HashMap<>();
        final int online = server == null ? 0 : server.getPlayerCount();
        final int max = server == null ? 0 : server.getPlayerList().getMaxPlayers();
        final int ping = player == null || player.connection == null ? 0
                : Math.max(0, player.connection.latency());
        float mspt = server == null ? 0.0F : server.getCurrentSmoothedTickTime();
        if (server != null && (!Float.isFinite(mspt) || mspt <= 0.0F)) {
            mspt = server.getAverageTickTimeNanos() / 1_000_000.0F;
        }
        if (!Float.isFinite(mspt) || mspt < 0.0F) {
            mspt = 0.0F;
        }
        final double tps = mspt <= 50.0F ? 20.0
                : (mspt <= 0.0F ? 20.0 : Math.min(20.0, 1000.0 / mspt));
        final String world = player == null ? "-"
                : player.level().dimension().identifier().getPath();
        values.put("online", Integer.toString(online));
        values.put("max", Integer.toString(max));
        values.put("ping", Integer.toString(ping));
        values.put("tps", String.format(Locale.ROOT, "%.1f", tps));
        values.put("mspt", String.format(Locale.ROOT, "%.1f", mspt));
        values.put("world", world);
        values.put("version", SharedConstants.getCurrentVersion().name());
        values.put("player", player == null ? "" : player.getScoreboardName());
        return values;
    }
}
