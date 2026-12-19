package io.mikaple.crythst.creative.auth;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** {@code /register}, {@code /login}, {@code /changepassword} and {@code /premium}. */
public final class AuthCommands {
    private static final int MIN_PASSWORD_LENGTH = 4;

    private AuthCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String root : List.of("register", "reg")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("password", net.minecraft.commands.arguments.StringArgument.word())
                            .then(Commands.argument("confirm", net.minecraft.commands.arguments.StringArgument.word())
                                    .executes(AuthCommands::register))));
        }
        for (String root : List.of("login", "l")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("password", net.minecraft.commands.arguments.StringArgument.word())
                            .executes(AuthCommands::login)));
        }
        for (String root : List.of("changepassword", "cpd")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("oldPassword", net.minecraft.commands.arguments.StringArgument.word())
                            .then(Commands.argument("newPassword", net.minecraft.commands.arguments.StringArgument.word())
                                    .executes(AuthCommands::changePassword))));
        }
        dispatcher.register(Commands.literal("premium")
                .executes(AuthCommands::togglePremium)
                .then(Commands.literal("on").executes(context -> setPremium(context, true)))
                .then(Commands.literal("off").executes(context -> setPremium(context, false))));
    }

    private static int register(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("You are already logged in"));
            return 0;
        }
        final String password = net.minecraft.commands.arguments.StringArgument.getString(context, "password");
        final String confirm = net.minecraft.commands.arguments.StringArgument.getString(context, "confirm");
        if (password.length() < MIN_PASSWORD_LENGTH) {
            Messages.send(player, Messages.error("Password must be at least "
                    + MIN_PASSWORD_LENGTH + " characters"));
            return 0;
        }
        if (!password.equals(confirm)) {
            Messages.send(player, Messages.error("Passwords do not match"));
            return 0;
        }
        if (!AuthStore.register(player.getScoreboardName(), password)) {
            Messages.send(player, Messages.error("This account is already registered; use /login"));
            return 0;
        }
        AuthService.markAuthenticated(player);
        Messages.send(player, Messages.success("Registered and logged in"));
        return 1;
    }

    private static int login(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("You are already logged in"));
            return 0;
        }
        final String password = net.minecraft.commands.arguments.StringArgument.getString(context, "password");
        if (!AuthStore.hasPassword(player.getScoreboardName())) {
            Messages.send(player, Messages.error("Please register first with /register <password> <confirm>"));
            return 0;
        }
        if (!AuthStore.verify(player.getScoreboardName(), password)) {
            Messages.send(player, Messages.error("Incorrect password"));
            return 0;
        }
        AuthService.markAuthenticated(player);
        Messages.send(player, Messages.success("Logged in"));
        return 1;
    }

    private static int changePassword(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("Please login first"));
            return 0;
        }
        final String oldPassword = net.minecraft.commands.arguments.StringArgument.getString(context, "oldPassword");
        final String newPassword = net.minecraft.commands.arguments.StringArgument.getString(context, "newPassword");
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            Messages.send(player, Messages.error("Password must be at least "
                    + MIN_PASSWORD_LENGTH + " characters"));
            return 0;
        }
        if (!AuthStore.changePassword(player.getScoreboardName(), oldPassword, newPassword)) {
            Messages.send(player, Messages.error("Incorrect current password"));
            return 0;
        }
        Messages.send(player, Messages.success("Password changed"));
        return 1;
    }

    private static int togglePremium(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("Please login first"));
            return 0;
        }
        final boolean enabled = !AuthStore.isPremium(player.getScoreboardName());
        return setPremium(context, enabled, player);
    }

    private static int setPremium(CommandContext<CommandSourceStack> context, boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("Please login first"));
            return 0;
        }
        return setPremium(context, enabled, player);
    }

    private static int setPremium(CommandContext<CommandSourceStack> context, boolean enabled,
                                  ServerPlayer player) {
        AuthStore.setPremium(player.getScoreboardName(), enabled);
        Messages.send(player, enabled
                ? Messages.success("Premium login enabled; reconnect with your premium account "
                        + "to log in automatically")
                : Messages.info("Premium login disabled"));
        return 1;
    }
}
