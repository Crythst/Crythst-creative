package io.mikaple.crythst.creative.core.command;

import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.essential.GameModeCommands;
import io.mikaple.crythst.creative.essential.SocialCommands;
import io.mikaple.crythst.creative.essential.TeleportCommands;
import io.mikaple.crythst.creative.essential.UtilityCommandGate;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotCommands;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Shared pre-parse interception for player commands on every command path. */
public final class CommandGate {
    private CommandGate() {
    }

    /** @return {@code true} when the command was handled or denied and dispatch should stop */
    public static boolean intercept(Commands commands, CommandSourceStack source, String raw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        String normalized = raw == null ? "" : raw.trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1).trim();
        }
        if (normalized.isEmpty()) {
            return false;
        }
        final String root = normalized.split("\\s+", 2)[0].toLowerCase(java.util.Locale.ROOT);
        if (!AuthService.isAuthenticated(player)
                && !AuthService.isAllowedWhenUnauthenticated(root)) {
            source.sendFailure(Messages.error("Please login or register first"));
            return true;
        }
        if (PlotCommands.tryHandleHome(source, raw)) {
            return true;
        }
        if (!PlotPermissions.canBypass(player)) {
            final Plot plot = PlotFlagRules.at(player.level(), player.blockPosition());
            if (plot != null && !PlotFlagRules.member(plot, player)) {
                final String blocked = plot.flagValue("plot.command.blocklist");
                if (blocked != null && !blocked.isBlank()) {
                    final String[] parts = normalized.split("\\s+");
                    for (String entry : blocked.split(",")) {
                        final String token = entry.trim().toLowerCase(java.util.Locale.ROOT);
                        if (token.isEmpty()) {
                            continue;
                        }
                        if (token.contains(" ")
                                ? normalized.toLowerCase(java.util.Locale.ROOT).startsWith(token)
                                : parts[0].equalsIgnoreCase(token)) {
                            source.sendFailure(Messages.error(
                                    "That command is blocked in this plot"));
                            return true;
                        }
                    }
                }
            }
        }
        if (SocialCommands.tryHandle(source, raw)) {
            return true;
        }
        if (TeleportCommands.tryHandle(source, raw)) {
            return true;
        }
        if (GameModeCommands.tryHandle(commands, source, raw)) {
            return true;
        }
        return UtilityCommandGate.tryHandle(commands, source, raw);
    }
}
