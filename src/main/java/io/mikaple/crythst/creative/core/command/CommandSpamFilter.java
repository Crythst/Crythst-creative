package io.mikaple.crythst.creative.core.command;

import java.util.Locale;
import java.util.Set;

/**
 * Keeps vanilla's command-rate kick only for commands that send chat-like
 * content. Creative building commands (plot, WorldEdit, teleport, gamemode,
 * etc.) must not trigger {@code disconnect.spam} when used quickly.
 */
public final class CommandSpamFilter {
    private static final Set<String> CHAT_ROOTS = Set.of(
            "me", "emote", "say", "msg", "message", "tell", "w", "whisper",
            "r", "reply", "pm", "dm", "teammsg", "tm", "tellraw", "broadcast");

    private static final ThreadLocal<String> CURRENT_ROOT = new ThreadLocal<>();

    private CommandSpamFilter() {
    }

    /** Records the command whose packet is currently being executed. */
    public static void recordCommand(String raw) {
        CURRENT_ROOT.set(rootOf(raw));
    }

    /**
     * Consumes the recorded command and returns whether vanilla command-spam
     * detection should run. Unknown/no recorded command keeps vanilla behavior.
     */
    public static boolean consumeShouldCheck() {
        final String root = CURRENT_ROOT.get();
        CURRENT_ROOT.remove();
        return root == null || isChatLikeRoot(root);
    }

    static boolean isChatLikeRoot(String root) {
        return root != null && CHAT_ROOTS.contains(root);
    }

    static String rootOf(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        if (value.isEmpty()) {
            return "";
        }
        String root = value.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        final int colon = root.indexOf(':');
        return colon >= 0 ? root.substring(colon + 1) : root;
    }
}
