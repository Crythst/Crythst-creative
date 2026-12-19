package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** {@code /collision} — toggles player/entity collision for the player. */
public final class CollisionCommands {
    private CollisionCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("collision")
                .executes(CollisionCommands::toggle)
                .then(Commands.literal("on").executes(context -> set(context, true)))
                .then(Commands.literal("off").executes(context -> set(context, false)))
                .then(Commands.literal("status").executes(CollisionCommands::status)));
    }

    private static int toggle(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean enabled = PlayerEntityCollision.toggle(player);
        send(player, enabled);
        return enabled ? 1 : 0;
    }

    private static int set(CommandContext<CommandSourceStack> context, boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        PlayerEntityCollision.set(player, enabled);
        send(player, enabled);
        return enabled ? 1 : 0;
    }

    private static int status(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("Player-entity collision: "
                + (PlayerEntityCollision.enabled(player) ? "enabled" : "disabled")));
        return 1;
    }

    private static void send(ServerPlayer player, boolean enabled) {
        Messages.send(player, enabled
                ? Messages.success("Player-entity collision enabled")
                : Messages.info("Player-entity collision disabled"));
    }
}
