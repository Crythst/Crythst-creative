package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Direct Essentials-style private messages and replies. */
public final class SocialCommands {
    private static final Map<UUID, UUID> REPLY_TARGETS = new HashMap<>();
    private static final Map<UUID, Long> REPLY_TIMES = new HashMap<>();
    private static final long REPLY_TIMEOUT_MILLIS = 180_000L;

    private SocialCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String root : java.util.List.of("r", "reply")) {
            dispatcher.register(Commands.literal(root)
                    .then(Commands.argument("message", StringArgument.greedyString())
                            .executes(SocialCommands::reply)));
        }
        // /whisper is a Crythst Creative alias of /msg; mirror it in the tree
        // when the vanilla /msg node is already registered.
        if (dispatcher.getRoot().getChild("whisper") == null) {
            final var msg = dispatcher.getRoot().getChild("msg");
            if (msg != null) {
                dispatcher.register(Commands.literal("whisper").redirect(msg));
            }
        }
    }

    /** Intercepts bare {@code /msg}/{@code /tell}/{@code /w}/{@code /whisper}. */
    public static boolean tryHandle(CommandSourceStack source, String raw) {
        if (!(source.getEntity() instanceof ServerPlayer sender)) {
            return false;
        }
        final String command = strip(raw);
        if (command.isEmpty()) {
            return false;
        }
        final String[] parts = command.split("\\s+", 3);
        if (parts.length < 3) {
            return false;
        }
        final String root = parts[0].toLowerCase(Locale.ROOT);
        if (!root.equals("msg") && !root.equals("tell") && !root.equals("w")
                && !root.equals("whisper")) {
            return false;
        }
        final String targetName = parts[1];
        final String message = parts[2];
        if (targetName.startsWith("@")) {
            return false;
        }
        final ServerPlayer target = sender.level().getServer().getPlayerList()
                .getPlayerByName(targetName);
        if (target == null) {
            Messages.send(sender, Messages.error("Player not found: " + targetName));
            return true;
        }
        send(sender, target, message);
        return true;
    }

    private static int reply(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer sender = CommandSupport.player(context);
        final UUID targetId = REPLY_TARGETS.get(sender.getUUID());
        final long at = REPLY_TIMES.getOrDefault(sender.getUUID(), 0L);
        if (targetId == null || System.currentTimeMillis() - at > REPLY_TIMEOUT_MILLIS) {
            Messages.send(sender, Messages.error("No one to reply to"));
            return 0;
        }
        final ServerPlayer target = sender.level().getServer().getPlayerList()
                .getPlayer(targetId);
        if (target == null) {
            Messages.send(sender, Messages.error("That player is no longer online"));
            return 0;
        }
        final String message = StringArgument.getString(context, "message");
        send(sender, target, message);
        return 1;
    }

    private static void send(ServerPlayer sender, ServerPlayer target, String message) {
        final Component toSender = Component.literal("[私聊] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(sender.getScoreboardName() + " → "
                        + target.getScoreboardName() + ": ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(message).withStyle(ChatFormatting.WHITE));
        final Component toTarget = Component.literal("[私聊] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(sender.getScoreboardName() + " → 你: ")
                        .withStyle(ChatFormatting.GRAY))
                .append(Component.literal(message).withStyle(ChatFormatting.WHITE));
        Messages.send(sender, toSender);
        if (target != sender) {
            Messages.send(target, toTarget);
        }
        final long now = System.currentTimeMillis();
        REPLY_TARGETS.put(sender.getUUID(), target.getUUID());
        REPLY_TIMES.put(sender.getUUID(), now);
        REPLY_TARGETS.put(target.getUUID(), sender.getUUID());
        REPLY_TIMES.put(target.getUUID(), now);
    }

    public static void clear(UUID uuid) {
        REPLY_TARGETS.remove(uuid);
        REPLY_TIMES.remove(uuid);
    }

    public static void clearAll() {
        REPLY_TARGETS.clear();
        REPLY_TIMES.clear();
    }

    private static String strip(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        return value;
    }
}
