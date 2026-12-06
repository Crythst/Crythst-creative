package io.mikaple.crythst.creative.gsit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
                .executes(context -> spin(context, 10))
                .then(Commands.literal("stop").executes(GSitCommands::stopSpin))
                .then(Commands.argument("speed", IntegerArgumentType.integer(1, 20))
                        .executes(context -> spin(context,
                                IntegerArgumentType.getInteger(context, "speed")))));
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

    private static int spin(CommandContext<CommandSourceStack> context, int speed)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean spinning = GSitRuntime.toggleSpin(player, speed);
        Messages.send(player, spinning
                ? Messages.success("Spinning at " + speed)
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
