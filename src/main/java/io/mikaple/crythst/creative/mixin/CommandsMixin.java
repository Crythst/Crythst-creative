package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.auth.AuthService;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.essential.GameModeCommands;
import io.mikaple.crythst.creative.essential.SocialCommands;
import io.mikaple.crythst.creative.essential.TeleportCommands;
import io.mikaple.crythst.creative.essential.UtilityCommandGate;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforces the plot {@code plot.command.blocklist} flag for player commands. */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Inject(method = "performPrefixedCommand", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$blockPlotCommands(CommandSourceStack source, String command,
                                                   CallbackInfo callback) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!AuthService.isAuthenticated(player)) {
            String normalized = command.trim();
            while (normalized.startsWith("/")) {
                normalized = normalized.substring(1).trim();
            }
            final String root = normalized.isEmpty() ? ""
                    : normalized.split("\\s+", 2)[0].toLowerCase(java.util.Locale.ROOT);
            if (!AuthService.isAllowedWhenUnauthenticated(root)) {
                source.sendFailure(Messages.error("Please login or register first"));
                callback.cancel();
                return;
            }
        }
        if (!PlotPermissions.canBypass(player)) {
            final Plot plot = PlotFlagRules.at(player.level(), player.blockPosition());
            if (plot != null && !PlotFlagRules.member(plot, player)) {
                final String blocked = plot.flagValue("plot.command.blocklist");
                if (blocked != null && !blocked.isBlank()) {
                    String normalized = command.trim();
                    while (normalized.startsWith("/")) {
                        normalized = normalized.substring(1).trim();
                    }
                    if (!normalized.isEmpty()) {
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
                                callback.cancel();
                                return;
                            }
                        }
                    }
                }
            }
        }
        if (SocialCommands.tryHandle(source, command)) {
            callback.cancel();
            return;
        }
        if (TeleportCommands.tryHandle(source, command)) {
            callback.cancel();
            return;
        }
        if (GameModeCommands.tryHandle((Commands) (Object) this, source, command)) {
            callback.cancel();
            return;
        }
        if (UtilityCommandGate.tryHandle((Commands) (Object) this, source, command)) {
            callback.cancel();
        }
    }
}
