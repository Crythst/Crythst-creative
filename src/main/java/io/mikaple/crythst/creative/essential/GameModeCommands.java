package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.Locale;

/** Opens /gamemode to players and adds gmc/gms/gma/gmsp shortcuts. */
public final class GameModeCommands {
    private GameModeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerAlias(dispatcher, "gmc", GameType.CREATIVE);
        registerAlias(dispatcher, "gms", GameType.SURVIVAL);
        registerAlias(dispatcher, "gma", GameType.ADVENTURE);
        registerAlias(dispatcher, "gmsp", GameType.SPECTATOR);
        registerAlias(dispatcher, "gmspec", GameType.SPECTATOR);
    }

    private static void registerAlias(CommandDispatcher<CommandSourceStack> dispatcher,
                                      String name, GameType mode) {
        dispatcher.register(Commands.literal(name)
                .requires(CommandSupport.requirement(source ->
                        source.getEntity() instanceof ServerPlayer player
                                && CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)))
                .executes(context -> changeSelf(context, mode))
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(CommandSupport.requirement(GameModeCommands::canChangeOthers))
                        .executes(context -> changeOther(context, mode))));
    }

    private static boolean canChangeOthers(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        return CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)
                && CreativePermissions.allowed(player, CreativePermissions.ESSENTIAL_ADMIN);
    }

    private static int changeSelf(CommandContext<CommandSourceStack> context, GameType mode)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        GameModeCommand.setGameMode(player, mode);
        return 1;
    }

    private static int changeOther(CommandContext<CommandSourceStack> context, GameType mode)
            throws CommandSyntaxException {
        final ServerPlayer actor = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        UtilityCommandGate.performElevated(actor,
                "gamemode " + mode.getName() + " " + target.getScoreboardName());
        return 1;
    }

    /**
     * Intercepts bare {@code /gamemode} before vanilla's OP permission check.
     * Players may only change their own mode unless they have
     * {@code crythst.creative.essential.admin}.
     */
    public static boolean tryHandle(Commands commands, CommandSourceStack source, String raw) {
        if (UtilityCommandGate.isElevating()
                || !(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        final String command = strip(raw);
        if (command.isEmpty()) {
            return false;
        }
        final String[] parts = command.split("\\s+");
        if (parts[0].indexOf(':') >= 0 || !parts[0].equalsIgnoreCase("gamemode")) {
            return false;
        }
        if (parts.length != 2 && parts.length != 3) {
            Messages.send(player, Messages.error(
                    "Usage: /gamemode <survival|creative|adventure|spectator> [player]"));
            return true;
        }
        final GameType mode = parseMode(parts[1]);
        if (mode == null) {
            Messages.send(player, Messages.error("Unknown game mode: " + parts[1]));
            return true;
        }
        if (!CreativePermissions.allowed(player, CreativePermissions.GAMEMODE)) {
            Messages.send(player, Messages.error("You do not have permission to change game mode"));
            return true;
        }
        if (parts.length == 2) {
            GameModeCommand.setGameMode(player, mode);
            return true;
        }
        final String target = parts[2];
        if (!canChangeOthers(source)) {
            if (!isSelfReference(player, target)) {
                Messages.send(player, Messages.error(
                        "You can only change your own game mode"));
                return true;
            }
            GameModeCommand.setGameMode(player, mode);
            return true;
        }
        UtilityCommandGate.performElevated(player,
                "gamemode " + mode.getName() + " " + target);
        return true;
    }

    private static boolean isSelfReference(ServerPlayer player, String target) {
        return target.equals("@s")
                || target.equalsIgnoreCase(player.getScoreboardName());
    }

    static GameType parseMode(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "survival", "s" -> GameType.SURVIVAL;
            case "creative", "c" -> GameType.CREATIVE;
            case "adventure", "a" -> GameType.ADVENTURE;
            case "spectator", "sp", "spec" -> GameType.SPECTATOR;
            default -> null;
        };
    }

    private static String strip(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        return value;
    }
}
