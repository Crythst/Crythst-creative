package io.mikaple.crythst.creative.auth;

import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.SharedConstants;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Login sessions, premium login handshake state and chat hover info. */
public final class AuthService {
    private static final Set<UUID> AUTHENTICATED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> PREMIUM_SESSION = ConcurrentHashMap.newKeySet();
    private static final Set<String> UNAUTHENTICATED_COMMANDS = Set.of(
            "register", "reg", "login", "l", "changepassword", "cpd");

    private AuthService() {
    }

    public static void onJoin(ServerPlayer player) {
        final UUID uuid = player.getUUID();
        AUTHENTICATED.remove(uuid);
        PREMIUM_SESSION.remove(uuid);
        final String name = name(player);
        final boolean premiumSuccess = AuthStore.consumePremiumSuccess(name);
        final boolean onlineMode = player.level().getServer() != null
                && player.level().getServer().usesAuthentication();
        final boolean fallbackUsed = AuthStore.consumeOfflineFallbackUsed(name);

        if (premiumSuccess || onlineMode) {
            AUTHENTICATED.add(uuid);
            PREMIUM_SESSION.add(uuid);
            Messages.send(player, Messages.success("Logged in with premium account"));
            return;
        }
        if (fallbackUsed) {
            Messages.send(player, Messages.warning(
                    "Premium login failed previously; this attempt uses offline login once"));
        }
        if (!AuthStore.hasPassword(name)) {
            Messages.send(player, Messages.info(
                    "Please register with /register <password> <confirm>"));
        } else {
            Messages.send(player, Messages.info("Please login with /login <password>"));
        }
    }

    public static void onQuit(ServerPlayer player) {
        clear(player.getUUID());
    }

    public static void markAuthenticated(ServerPlayer player) {
        AUTHENTICATED.add(player.getUUID());
        PREMIUM_SESSION.remove(player.getUUID());
    }

    public static boolean isAuthenticated(ServerPlayer player) {
        return player != null && AUTHENTICATED.contains(player.getUUID());
    }

    public static boolean isAllowedWhenUnauthenticated(String commandRoot) {
        return commandRoot != null && UNAUTHENTICATED_COMMANDS.contains(commandRoot);
    }

    public static boolean shouldForcePremium(String playerName) {
        return AuthStore.shouldForcePremium(playerName);
    }

    public static void markPremiumSuccess(String playerName) {
        AuthStore.markPremiumSuccess(playerName);
    }

    public static void markPremiumFailure(String playerName) {
        AuthStore.markPremiumFailure(playerName);
    }

    public static List<String> hoverLines(ServerPlayer player) {
        final String name = name(player);
        final String world = player.level().dimension().identifier().toString();
        final String version = SharedConstants.getCurrentVersion().name();
        final String premium;
        if (!AuthStore.isPremium(name)) {
            premium = "disabled";
        } else if (PREMIUM_SESSION.contains(player.getUUID())) {
            premium = "enabled (verified)";
        } else if (isAuthenticated(player)) {
            premium = "enabled (offline session)";
        } else {
            premium = "enabled (not logged in)";
        }
        return List.of("World: " + world, "Version: " + version,
                "Premium login: " + premium);
    }

    public static void clear(UUID uuid) {
        AUTHENTICATED.remove(uuid);
        PREMIUM_SESSION.remove(uuid);
    }

    public static void clearAll() {
        AUTHENTICATED.clear();
        PREMIUM_SESSION.clear();
    }

    private static String name(ServerPlayer player) {
        return player.getScoreboardName();
    }
}
