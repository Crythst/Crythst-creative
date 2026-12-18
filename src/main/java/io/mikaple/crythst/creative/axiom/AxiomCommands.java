package io.mikaple.crythst.creative.axiom;

import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import io.mikaple.crythst.creative.axiom.protocol.AxiomPermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Manual Axiom handshake retry command. */
public final class AxiomCommands {
    private AxiomCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("axiomhandshake")
                .executes(AxiomCommands::retrySelf)
                .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                                builder.suggest(player.getScoreboardName());
                            }
                            return builder.buildFuture();
                        }))
                        .requires(CommandSupport.requirement(AxiomCommands::canRetryOthers))
                        .executes(AxiomCommands::retryOther)));
    }

    private static int retrySelf(CommandContext<CommandSourceStack> context) {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return failure(context.getSource(), "Run /axiomhandshake <player> from the console");
        }
        return retry(context.getSource(), player);
    }

    private static int retryOther(CommandContext<CommandSourceStack> context) {
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "player");
        final ServerPlayer target = context.getSource().getServer().getPlayerList()
                .getPlayerByName(name);
        if (target == null) {
            return failure(context.getSource(), "Player not online: " + name);
        }
        return retry(context.getSource(), target);
    }

    private static int retry(CommandSourceStack source, ServerPlayer target) {
        if (!AxiomModule.canUseAxiom(target)) {
            return failure(source, target.getScoreboardName()
                    + " is missing axiom.use permission (op or grant the node)");
        }
        if (!AxiomModule.hasAxiomClient(target)) {
            return failure(source, target.getScoreboardName()
                    + " is not advertising the Axiom client channel");
        }
        if (!AxiomModule.forceHandshake(target)) {
            return failure(source, "Axiom handshake could not be started");
        }
        source.sendSuccess(() -> Component.literal("Sent Axiom handshake to "
                + target.getScoreboardName()), false);
        return 1;
    }

    private static boolean canRetryOthers(CommandSourceStack source) {
        final ServerPlayer player = source.getPlayer();
        return player == null || AxiomPermissions.hasAll(player);
    }

    private static int failure(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
