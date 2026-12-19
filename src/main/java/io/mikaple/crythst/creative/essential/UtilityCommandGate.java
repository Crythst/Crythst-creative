package io.mikaple.crythst.creative.essential;

import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Opens vanilla {@code /weather} and {@code /time} to normal players with a
 * per-player cooldown. The vanilla command is executed with elevated
 * permissions, but only after the root command has been checked and the
 * cooldown consumed.
 */
public final class UtilityCommandGate {
    private static final ThreadLocal<Boolean> ELEVATING = ThreadLocal.withInitial(() -> false);
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    private UtilityCommandGate() {
    }

    /** @return {@code true} when the original dispatch should be cancelled */
    public static boolean tryHandle(Commands commands, CommandSourceStack source, String raw) {
        if (ELEVATING.get() || !CreativeConfigs.get().openWeatherTimeCommands
                || !(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        final String command = strip(raw);
        if (command.isEmpty()) {
            return false;
        }
        final String[] parts = command.split("\\s+");
        // Explicitly namespaced commands such as /minecraft:weather and
        // /minecraft:time stay on the vanilla command path (OP permissions,
        // no cooldown).
        if (parts[0].indexOf(':') >= 0) {
            return false;
        }
        final String root = parts[0].toLowerCase(Locale.ROOT);
        final boolean weather = root.equals("weather");
        final boolean time = root.equals("time");
        if (!weather && !time) {
            return false;
        }
        final boolean admin = CreativePermissions.allowed(player,
                CreativePermissions.ESSENTIAL_ADMIN);
        final boolean query = time && parts.length > 1 && parts[1].equalsIgnoreCase("query");
        if (!query && !admin) {
            final int cooldownSeconds = Math.max(0,
                    CreativeConfigs.get().weatherTimeCooldownSeconds);
            if (cooldownSeconds > 0) {
                final long now = System.currentTimeMillis();
                final long readyAt = LAST_USE.getOrDefault(player.getUUID(), 0L)
                        + cooldownSeconds * 1000L;
                if (now < readyAt) {
                    final long remaining = (readyAt - now + 999L) / 1000L;
                    Messages.send(player, Messages.error(
                            "Weather/time commands are on cooldown for " + remaining + "s"));
                    return true;
                }
                LAST_USE.put(player.getUUID(), now);
            }
        }

        final CommandSourceStack elevated = source.withMaximumPermission(
                PermissionSet.ALL_PERMISSIONS);
        ELEVATING.set(true);
        try {
            commands.performPrefixedCommand(elevated, raw);
        } finally {
            ELEVATING.set(false);
        }
        return true;
    }

    static boolean isElevating() {
        return ELEVATING.get();
    }

    /** Runs a command with full permission for internal menu actions. */
    public static void performElevated(ServerPlayer player, String raw) {
        if (player == null || player.level().getServer() == null) {
            return;
        }
        final CommandSourceStack source = player.createCommandSourceStack()
                .withMaximumPermission(PermissionSet.ALL_PERMISSIONS);
        ELEVATING.set(true);
        try {
            player.level().getServer().getCommands().performPrefixedCommand(source, raw);
        } finally {
            ELEVATING.set(false);
        }
    }

    public static void clear(UUID uuid) {
        LAST_USE.remove(uuid);
    }

    public static void clearAll() {
        LAST_USE.clear();
    }

    private static String strip(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        return value;
    }
}
