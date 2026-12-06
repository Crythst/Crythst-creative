package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.message.Messages;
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
        if (!(source.getEntity() instanceof ServerPlayer player)
                || PlotPermissions.canBypass(player)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(player.level(), player.blockPosition());
        if (plot == null || PlotFlagRules.member(plot, player)) {
            return;
        }
        final String blocked = plot.flagValue("plot.command.blocklist");
        if (blocked == null || blocked.isBlank()) {
            return;
        }
        String normalized = command.trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1).trim();
        }
        if (normalized.isEmpty()) {
            return;
        }
        final String[] parts = normalized.split("\\s+");
        for (String entry : blocked.split(",")) {
            final String token = entry.trim().toLowerCase(java.util.Locale.ROOT);
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains(" ")) {
                if (normalized.toLowerCase(java.util.Locale.ROOT).startsWith(token)) {
                    source.sendFailure(Messages.error("That command is blocked in this plot"));
                    callback.cancel();
                    return;
                }
            } else if (parts[0].equalsIgnoreCase(token)) {
                source.sendFailure(Messages.error("That command is blocked in this plot"));
                callback.cancel();
                return;
            }
        }
    }
}
