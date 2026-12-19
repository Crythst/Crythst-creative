package io.mikaple.crythst.creative.auth;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

/** AuthMe-aligned login, registration, session and admin commands (no 2FA/TOTP). */
public final class AuthCommands {
    private AuthCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String root : List.of("register", "reg")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("password", StringArgument.word())
                            .then(Commands.argument("confirm", StringArgument.word())
                                    .executes(AuthCommands::register))));
        }
        for (String root : List.of("login", "l", "log")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("password", StringArgument.word())
                            .executes(AuthCommands::login)));
        }
        for (String root : List.of("changepassword", "cpd")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("oldPassword", StringArgument.word())
                            .then(Commands.argument("newPassword", StringArgument.word())
                                    .executes(AuthCommands::changePassword))));
        }
        dispatcher.register(Commands.literal("logout").executes(AuthCommands::logout));
        dispatcher.register(Commands.literal("unregister")
                .then(Commands.argument("password", StringArgument.word())
                        .executes(AuthCommands::unregister)));
        dispatcher.register(Commands.literal("premium")
                .executes(AuthCommands::togglePremium)
                .then(Commands.literal("on").executes(context -> setPremium(context, true)))
                .then(Commands.literal("off").executes(context -> setPremium(context, false))));
        registerAdmin(dispatcher);
    }

    private static void registerAdmin(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("authme")
                .requires(CommandSupport.requirement(AuthCommands::canAdmin))
                .executes(context -> {
                    reply(context.getSource(), Component.literal(
                            "Usage: /authme reload|version|accounts [player]|"
                                    + "unregister <player>|changepassword <player> <password>"));
                    return 1;
                })
                .then(Commands.literal("reload").executes(context -> {
                    AuthConfigs.reload();
                    reply(context.getSource(), Messages.success("Auth config reloaded"));
                    return 1;
                }))
                .then(Commands.literal("version").executes(context -> {
                    reply(context.getSource(), Messages.info(
                            "Crythst auth (AuthMe-aligned, PBKDF2, no 2FA/TOTP)"));
                    return 1;
                }))
                .then(Commands.literal("accounts")
                        .executes(context -> {
                            final List<String> names = AuthStore.accountNames();
                            reply(context.getSource(), Messages.info(names.isEmpty()
                                    ? "No registered accounts"
                                    : "Accounts (" + names.size() + "): " + String.join(", ", names)));
                            return 1;
                        })
                        .then(Commands.argument("player", StringArgument.word())
                                .executes(AuthCommands::accountInfo)))
                .then(Commands.literal("unregister")
                        .then(Commands.argument("player", StringArgument.word())
                                .executes(AuthCommands::adminUnregister)))
                .then(Commands.literal("changepassword")
                        .then(Commands.argument("player", StringArgument.word())
                                .then(Commands.argument("password", StringArgument.word())
                                        .executes(AuthCommands::adminChangePassword)))));
    }

    private static boolean canAdmin(CommandSourceStack source) {
        return CreativePermissions.allowed(source, CreativePermissions.AUTH_ADMIN);
    }

    private static int register(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final AuthConfig config = AuthConfigs.get();
        if (!config.registrationEnabled) {
            Messages.send(player, Messages.error("Registration is disabled"));
            return 0;
        }
        if (AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("You are already logged in"));
            return 0;
        }
        final String password = StringArgument.getString(context, "password");
        final String confirm = StringArgument.getString(context, "confirm");
        final String invalid = validatePassword(password, config);
        if (invalid != null) {
            Messages.send(player, Messages.error(invalid));
            return 0;
        }
        if (!password.equals(confirm)) {
            Messages.send(player, Messages.error("Passwords do not match"));
            return 0;
        }
        final String ip = player.getIpAddress();
        if (config.maxRegPerIp > 0 && AuthStore.registrationsFromIp(ip) >= config.maxRegPerIp) {
            Messages.send(player, Messages.error("Too many registrations from this IP address"));
            return 0;
        }
        if (!AuthStore.register(player.getScoreboardName(), password,
                ip == null ? "" : ip)) {
            Messages.send(player, Messages.error(
                    "This account is already registered; use /login"));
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
        final AuthConfig config = AuthConfigs.get();
        final String password = StringArgument.getString(context, "password");
        if (!AuthStore.hasPassword(player.getScoreboardName())) {
            Messages.send(player, Messages.error(
                    "Please register first with /register <password> <confirm>"));
            return 0;
        }
        if (config.preventOtherCase && !AuthStore.nameCaseMatches(player.getScoreboardName())) {
            Messages.send(player, Messages.error("Wrong username capitalization"));
            return 0;
        }
        if (!AuthStore.verify(player.getScoreboardName(), password)) {
            if (config.kickOnWrongPassword) {
                player.connection.disconnect(Component.literal("Incorrect password"));
            } else {
                Messages.send(player, Messages.error("Incorrect password"));
            }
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
        final String oldPassword = StringArgument.getString(context, "oldPassword");
        final String newPassword = StringArgument.getString(context, "newPassword");
        final String invalid = validatePassword(newPassword, AuthConfigs.get());
        if (invalid != null) {
            Messages.send(player, Messages.error(invalid));
            return 0;
        }
        if (!AuthStore.changePassword(player.getScoreboardName(), oldPassword, newPassword)) {
            Messages.send(player, Messages.error("Incorrect current password"));
            return 0;
        }
        Messages.send(player, Messages.success("Password changed"));
        return 1;
    }

    private static int logout(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("You are not logged in"));
            return 0;
        }
        AuthService.logout(player);
        return 1;
    }

    private static int unregister(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("Please login first"));
            return 0;
        }
        final String password = StringArgument.getString(context, "password");
        if (!AuthStore.verify(player.getScoreboardName(), password)) {
            Messages.send(player, Messages.error("Incorrect password"));
            return 0;
        }
        AuthStore.deleteAccount(player.getScoreboardName());
        AuthService.logout(player);
        Messages.send(player, Messages.success("Account unregistered"));
        return 1;
    }

    private static int togglePremium(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!AuthService.isAuthenticated(player)) {
            Messages.send(player, Messages.error("Please login first"));
            return 0;
        }
        return setPremium(context, !AuthStore.isPremium(player.getScoreboardName()), player);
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

    private static int accountInfo(CommandContext<CommandSourceStack> context) {
        final String name = StringArgument.getString(context, "player");
        reply(context.getSource(), Messages.info(name + ": registered="
                + AuthStore.hasAccount(name)
                + " password=" + AuthStore.hasPassword(name)
                + " premium=" + AuthStore.isPremium(name)));
        return 1;
    }

    private static int adminUnregister(CommandContext<CommandSourceStack> context) {
        final String name = StringArgument.getString(context, "player");
        final boolean removed = AuthStore.deleteAccount(name);
        final ServerPlayer online = context.getSource().getServer().getPlayerList()
                .getPlayerByName(name);
        if (online != null && AuthService.isAuthenticated(online)) {
            AuthService.logout(online);
        }
        reply(context.getSource(), removed
                ? Messages.success("Unregistered " + name)
                : Messages.error("Account not found: " + name));
        return removed ? 1 : 0;
    }

    private static int adminChangePassword(CommandContext<CommandSourceStack> context) {
        final String name = StringArgument.getString(context, "player");
        final String password = StringArgument.getString(context, "password");
        final String invalid = validatePassword(password, AuthConfigs.get());
        if (invalid != null) {
            reply(context.getSource(), Messages.error(invalid));
            return 0;
        }
        if (!AuthStore.hasAccount(name)) {
            reply(context.getSource(), Messages.error("Account not found: " + name));
            return 0;
        }
        AuthStore.setPassword(name, password);
        reply(context.getSource(), Messages.success("Password changed for " + name));
        return 1;
    }

    static String validatePassword(String password, AuthConfig config) {
        if (password == null) {
            return "Password is required";
        }
        if (password.length() < config.minPasswordLength) {
            return "Password must be at least " + config.minPasswordLength + " characters";
        }
        if (password.length() > config.maxPasswordLength) {
            return "Password must be at most " + config.maxPasswordLength + " characters";
        }
        for (int i = 0; i < password.length(); i++) {
            final char c = password.charAt(i);
            if (c < 33 || c > 126) {
                return "Password may only contain visible ASCII characters";
            }
        }
        if (config.unsafePasswords.contains(password.toLowerCase(Locale.ROOT))) {
            return "That password is not allowed";
        }
        return null;
    }

    private static void reply(CommandSourceStack source, Component message) {
        final ServerPlayer player = source.getPlayer();
        if (player != null) {
            Messages.send(player, message);
        } else {
            source.sendSuccess(() -> message, false);
        }
    }
}
