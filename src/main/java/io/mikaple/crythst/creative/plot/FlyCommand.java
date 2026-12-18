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
 * <p>Plot owners may set {@code movement.flight.mode}; the flag is applied
 * once when a player enters the plot. After that {@code /fly} always lets the
 * player control their own flight. The command is intentionally not tied to a
 * permission node so creative servers work out of the box.</p>
 */
public final class FlyCommand {
    private FlyCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fly")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel())))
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
}
