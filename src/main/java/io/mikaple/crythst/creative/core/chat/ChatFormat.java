package io.mikaple.crythst.creative.core.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.List;

/** Shared server chat formatting. */
public final class ChatFormat {
    /** Light blue with a slight gray cast. */
    public static final int NAME_COLOR = 0xA8C0CC;
    public static final TextColor NAME_TEXT_COLOR = TextColor.fromRgb(NAME_COLOR);

    private ChatFormat() {
    }

    public static String format(String playerName, String message) {
        final String name = safe(playerName);
        final String text = safe(message);
        return name + " > " + text;
    }

    /**
     * Builds {@code name > message}:
     * the name suggests {@code /tp <name>} on click, the message text is white,
     * and clicking the gray {@code >} copies the message to the clipboard.
     */
    public static Component formatComponent(String playerName, String message) {
        return formatComponent(playerName, message, List.of());
    }

    public static Component formatComponent(String playerName, String message,
                                            List<String> hoverLines) {
        final String name = safe(playerName);
        final String text = safe(message);
        final Component nameHover = hoverLines == null || hoverLines.isEmpty()
                ? Component.literal("点击建议 /tp " + name)
                : Component.literal(String.join("\n", hoverLines));

        final MutableComponent namePart = Component.literal(name).withStyle(style -> style
                .withColor(NAME_TEXT_COLOR)
                .withClickEvent(new ClickEvent.SuggestCommand("/tp " + name))
                .withHoverEvent(new HoverEvent.ShowText(nameHover)));
        final Component leadingSpace = Component.literal(" ").withStyle(ChatFormatting.GRAY);
        final MutableComponent separator = Component.literal(">").withStyle(style -> style
                .withColor(ChatFormatting.GRAY)
                .withClickEvent(new ClickEvent.CopyToClipboard(text))
                .withHoverEvent(new HoverEvent.ShowText(
                        Component.literal("点击复制聊天信息"))));
        final Component trailingSpace = Component.literal(" ").withStyle(ChatFormatting.GRAY);
        final MutableComponent messagePart = Component.literal(text)
                .withStyle(ChatFormatting.WHITE);
        // Use an unstyled root so the name's click/hover style is not inherited
        // by the message body (and copy click/hover stays only on the '>').
        final MutableComponent root = Component.empty();
        root.append(namePart);
        root.append(leadingSpace);
        root.append(separator);
        root.append(trailingSpace);
        root.append(messagePart);
        return root;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
