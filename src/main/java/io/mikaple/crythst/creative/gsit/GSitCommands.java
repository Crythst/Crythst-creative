package io.mikaple.crythst.creative.gsit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** GSit-style /sit, /lay and /spin commands. */
public final class GSitCommands {
    private GSitCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sit").executes(GSitCommands::sit));
        dispatcher.register(Commands.literal("lay").executes(GSitCommands::lay));
        dispatcher.register(Commands.literal("spin")
                .executes(GSitCommands::spin)
                .then(Commands.literal("stop").executes(GSitCommands::stopSpin)));
    }

    private static int sit(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean sitting = GSitRuntime.toggleSit(player);
        Messages.send(player, sitting
                ? Messages.success("You are now sitting")
                : Messages.info("You stood up"));
        return 1;
    }

    private static int lay(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean laying = GSitRuntime.toggleLay(player);
        Messages.send(player, laying
                ? Messages.success("You are now laying down")
                : Messages.info("You stood up"));
        return 1;
    }

    private static int spin(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!GSitRuntime.canSpin(player) && !GSitRuntime.isSpinning(player)) {
            Messages.send(player, Messages.error(
                    "Stand on the ground, stop sneaking and leave vehicles first"));
            return 0;
        }
        final boolean spinning = GSitRuntime.toggleSpin(player);
        Messages.send(player, spinning
                ? Messages.success("Spinning")
                : Messages.info("Stopped spinning"));
        return 1;
    }

    private static int stopSpin(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        GSitRuntime.stopSpin(player);
        Messages.send(player, Messages.info("Stopped spinning"));
        return 1;
    }
}
