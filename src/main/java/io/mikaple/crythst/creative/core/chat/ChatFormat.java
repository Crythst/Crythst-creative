package io.mikaple.crythst.creative.core.chat;

/** Shared server chat formatting. */
public final class ChatFormat {
    private ChatFormat() {
    }

    public static String format(String playerName, String message) {
        final String name = playerName == null ? "" : playerName;
        final String text = message == null ? "" : message;
        return name + " > " + text;
    }
}
