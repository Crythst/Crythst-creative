package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * {@code /fly [on|off|status]} — lets players control their own flight.
 *
 * <p>Plot owners may set {@code movement.flight.mode} to {@code false} to
 * disable flight for guests; the command respects that flag, while admins with
 * plot bypass can still fly. The command is intentionally not tied to a
 * permission node so creative servers work out of the box.</p>
 */
public final class FlyCommand {
    private FlyCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fly")
                .requires(source -> CreativeDimensions.isEnabled(source.getLevel()))
                .executes(context -> set(context, null))
                .then(Commands.literal("on").executes(context -> set(context, true)))
                .then(Commands.literal("off").executes(context -> set(context, false)))
                .then(Commands.literal("status").executes(FlyCommand::status)));
    }

    private static int set(CommandContext<CommandSourceStack> context, Boolean value)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (player.gameMode() == GameType.SPECTATOR) {
            Messages.send(player, Messages.info("Spectators already fly"));
            return 1;
        }
        final boolean enable = value == null ? !player.getAbilities().mayfly : value;
        if (enable && flightBlocked(player)) {
            Messages.send(player, Messages.error("Flight is disabled on this plot"));
            return 0;
        }
        player.getAbilities().mayfly = enable;
        player.getAbilities().flying = enable;
        player.onUpdateAbilities();
        Messages.send(player, Messages.success(enable ? "Flight enabled" : "Flight disabled"));
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("Flight: "
                + (player.getAbilities().mayfly ? "enabled" : "disabled")));
        return 1;
    }

    private static boolean flightBlocked(ServerPlayer player) {
        if (PlotPermissions.canBypass(player)) {
            return false;
        }
        final Plot plot = PlotManager.get(player.level())
                .at(player.blockPosition()).orElse(null);
        return plot != null
                && "false".equals(plot.flagValue("movement.flight.mode"));
    }
}
