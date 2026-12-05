package io.mikaple.crythst.creative.core.message;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Small message facade shared by all ports.
 *
 * <p>Ports must not invent their own prefixes or formatting. Keeping messages
 * in one place makes command output consistent and easy to localize later.</p>
 */
public final class Messages {
    public static final String PREFIX = "Creative";

    private Messages() {
    }

    public static Component info(String text) {
        return prefix().append(Component.literal(text));
    }

    public static Component success(String text) {
        return prefix().append(Component.literal(text).withStyle(ChatFormatting.GREEN));
    }

    public static Component error(String text) {
        return prefix().append(Component.literal(text).withStyle(ChatFormatting.RED));
    }

    public static Component warning(String text) {
        return prefix().append(Component.literal(text).withStyle(ChatFormatting.YELLOW));
    }

    public static void send(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    public static void send(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }

    private static MutableComponent prefix() {
        return Component.literal("[" + PREFIX + "] ").withStyle(ChatFormatting.AQUA);
    }
}
