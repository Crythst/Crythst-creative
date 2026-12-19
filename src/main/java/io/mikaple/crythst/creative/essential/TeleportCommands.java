package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Player-friendly {@code /tp <player>} and {@code /tptoggle}. */
public final class TeleportCommands {
    private TeleportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tptoggle").executes(TeleportCommands::toggle));
    }

    private static int toggle(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean allowed = EssentialStore.toggleTp(player.getUUID().toString());
        Messages.send(player, allowed
                ? Messages.success("Other players can now /tp to you")
                : Messages.info("Other players can no longer /tp to you"));
        return 1;
    }

    /**
     * Intercepts {@code /tp <player>} before vanilla permission handling.
     * Other forms such as {@code /tp <target> <x> <y> <z>} are left to vanilla.
     *
     * @return {@code true} when the command was handled
     */
    public static boolean tryHandle(CommandSourceStack source, String raw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        final String command = strip(raw);
        if (command.isEmpty()) {
            return false;
        }
        final String[] parts = command.split("\\s+");
        if (parts.length != 2) {
            return false;
        }
        final String root = namespaceStripped(parts[0]);
        if (!root.equals("tp") && !root.equals("teleport")) {
            return false;
        }
        final String targetName = parts[1];
        if (targetName.startsWith("@")) {
            return false;
        }
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        final ServerPlayer target = server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            Messages.send(player, Messages.error("Player not found: " + targetName));
            return true;
        }
        if (target == player) {
            Messages.send(player, Messages.error("You cannot teleport to yourself"));
            return true;
        }
        if (!EssentialStore.tpAllowed(target.getUUID().toString())) {
            Messages.send(player, Messages.info(target.getScoreboardName()
                    + " has disabled /tp"));
            return true;
        }
        if (!EssentialRuntime.teleport(player, EssentialStore.StoredLocation.of(target))) {
            Messages.send(player, Messages.error("Could not teleport to "
                    + target.getScoreboardName()));
            return true;
        }
        Messages.send(player, Messages.success("Teleported to "
                + target.getScoreboardName()));
        return true;
    }

    private static String strip(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        return value;
    }

    private static String namespaceStripped(String token) {
        final String lower = token.toLowerCase(java.util.Locale.ROOT);
        final int colon = lower.indexOf(':');
        return colon < 0 ? lower : lower.substring(colon + 1);
    }
}
