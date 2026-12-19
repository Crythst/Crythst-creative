package io.mikaple.crythst.creative.core.display;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Small legacy {@code &}/{@code §} colour-code parser for configurable server text. */
public final class LegacyText {
    private LegacyText() {
    }

    public static Component parseLines(List<String> lines, Map<String, String> placeholders) {
        final MutableComponent result = Component.empty();
        if (lines == null) {
            return result;
        }
        boolean first = true;
        for (String line : lines) {
            if (!first) {
                result.append(Component.literal("\n"));
            }
            first = false;
            result.append(parse(apply(line, placeholders)));
        }
        return result;
    }

    public static Component parse(String input) {
        final MutableComponent result = Component.empty();
        if (input == null || input.isEmpty()) {
            return result;
        }
        Style style = Style.EMPTY;
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            final char current = input.charAt(i);
            if ((current == '&' || current == '§') && i + 1 < input.length()) {
                if (i + 8 <= input.length() && input.charAt(i + 1) == '#'
                        && isHex(input, i + 2, i + 8)) {
                    flush(result, text, style);
                    style = style.withColor(TextColor.fromRgb(
                            Integer.parseInt(input.substring(i + 2, i + 8), 16)));
                    i += 7;
                    continue;
                }
                final ChatFormatting formatting = ChatFormatting.getByCode(
                        Character.toLowerCase(input.charAt(i + 1)));
                if (formatting != null) {
                    flush(result, text, style);
                    style = apply(style, formatting);
                    i++;
                    continue;
                }
            }
            text.append(current);
        }
        flush(result, text, style);
        return result;
    }

    private static void flush(MutableComponent result, StringBuilder text, Style style) {
        if (text.length() == 0) {
            return;
        }
        result.append(Component.literal(text.toString()).withStyle(style));
        text.setLength(0);
    }

    private static Style apply(Style style, ChatFormatting formatting) {
        if (formatting == ChatFormatting.RESET) {
            return Style.EMPTY;
        }
        if (formatting.ordinal() <= ChatFormatting.WHITE.ordinal()) {
            return style.withColor(formatting);
        }
        return switch (formatting) {
            case BOLD -> style.withBold(true);
            case ITALIC -> style.withItalic(true);
            case UNDERLINE -> style.withUnderlined(true);
            case STRIKETHROUGH -> style.withStrikethrough(true);
            case OBFUSCATED -> style.withObfuscated(true);
            default -> style;
        };
    }

    private static String apply(String line, Map<String, String> placeholders) {
        if (line == null) {
            return "";
        }
        if (placeholders == null || placeholders.isEmpty()) {
            return line;
        }
        String result = line;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("{" + entry.getKey().toLowerCase(Locale.ROOT) + "}",
                    entry.getValue() == null ? "" : entry.getValue());
        }
        return result;
    }

    private static boolean isHex(String input, int start, int end) {
        for (int i = start; i < end; i++) {
            if (Character.digit(input.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}
