package io.mikaple.crythst.creative.auth;

import io.mikaple.crythst.creative.core.message.Messages;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Login sessions, premium handshake state, timeouts and chat hover info. */
public final class AuthService {
    private static final Set<UUID> AUTHENTICATED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> PREMIUM_SESSION = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> JOIN_TIMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_REMINDERS = new ConcurrentHashMap<>();

    private AuthService() {
    }

    public static void onJoin(ServerPlayer player) {
        final UUID uuid = player.getUUID();
        AUTHENTICATED.remove(uuid);
        PREMIUM_SESSION.remove(uuid);
        JOIN_TIMES.remove(uuid);
        LAST_REMINDERS.remove(uuid);
        final String name = name(player);
        final String ip = ip(player);
        final AuthConfig config = AuthConfigs.get();
        final boolean premiumSuccess = AuthStore.consumePremiumSuccess(name);
        final boolean onlineMode = player.level().getServer() != null
                && player.level().getServer().usesAuthentication();
        final boolean fallbackUsed = AuthStore.consumeOfflineFallbackUsed(name);

        if (premiumSuccess || onlineMode) {
            AUTHENTICATED.add(uuid);
            PREMIUM_SESSION.add(uuid);
            AuthStore.recordLogin(name, ip);
            Messages.send(player, Messages.success("Logged in with premium account"));
            sendWelcome(player);
            return;
        }
        if (fallbackUsed) {
            Messages.send(player, Messages.warning(
                    "Premium login failed previously; this attempt uses offline login once"));
        }
        if (config.sessionEnabled && AuthStore.hasPassword(name)
                && AuthStore.sessionValid(name, ip,
                Math.max(1, config.sessionTimeoutMinutes) * 60_000L)
                && (!config.preventOtherCase || AuthStore.nameCaseMatches(name))) {
            AUTHENTICATED.add(uuid);
            AuthStore.recordLogin(name, ip);
            Messages.send(player, Messages.success("Session restored; automatically logged in"));
            sendWelcome(player);
            return;
        }
        JOIN_TIMES.put(uuid, System.currentTimeMillis());
        if (config.applyBlindEffect) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,
                    Integer.MAX_VALUE, 0, false, false, false));
        }
        sendJoinPrompt(player);
    }

    public static void onQuit(ServerPlayer player) {
        clear(player.getUUID());
    }

    public static void tick(MinecraftServer server) {
        final AuthConfig config = AuthConfigs.get();
        final long now = System.currentTimeMillis();
        final long timeoutMillis = Math.max(0, config.loginTimeoutSeconds) * 1000L;
        final long reminderMillis = Math.max(0, config.reminderIntervalSeconds) * 1000L;
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            final UUID uuid = player.getUUID();
            if (isAuthenticated(player)) {
                JOIN_TIMES.remove(uuid);
                LAST_REMINDERS.remove(uuid);
                continue;
            }
            final long joined = JOIN_TIMES.computeIfAbsent(uuid, ignored -> now);
            if (timeoutMillis > 0 && now - joined >= timeoutMillis) {
                JOIN_TIMES.remove(uuid);
                LAST_REMINDERS.remove(uuid);
                player.connection.disconnect(Component.literal("Login timed out"));
                continue;
            }
            if (reminderMillis > 0) {
                final long last = LAST_REMINDERS.getOrDefault(uuid, joined);
                if (now - last >= reminderMillis) {
                    LAST_REMINDERS.put(uuid, now);
                    sendJoinPrompt(player);
                }
            }
        }
    }

    public static void markAuthenticated(ServerPlayer player) {
        final UUID uuid = player.getUUID();
        AUTHENTICATED.add(uuid);
        PREMIUM_SESSION.remove(uuid);
        JOIN_TIMES.remove(uuid);
        LAST_REMINDERS.remove(uuid);
        AuthStore.recordLogin(name(player), ip(player));
        if (AuthConfigs.get().applyBlindEffect) {
            player.removeEffect(MobEffects.BLINDNESS);
        }
    }

    public static void logout(ServerPlayer player) {
        final UUID uuid = player.getUUID();
        AUTHENTICATED.remove(uuid);
        PREMIUM_SESSION.remove(uuid);
        JOIN_TIMES.put(uuid, System.currentTimeMillis());
        LAST_REMINDERS.remove(uuid);
        AuthStore.clearSession(name(player));
        if (AuthConfigs.get().applyBlindEffect) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,
                    Integer.MAX_VALUE, 0, false, false, false));
        }
        Messages.send(player, Messages.info("Logged out"));
    }

    public static boolean isAuthenticated(ServerPlayer player) {
        return player != null && AUTHENTICATED.contains(player.getUUID());
    }

    public static boolean isAllowedWhenUnauthenticated(String commandRoot) {
        if (commandRoot == null) {
            return false;
        }
        final String normalized = commandRoot.trim().toLowerCase(Locale.ROOT)
                .replaceFirst("^/+", "");
        return AuthConfigs.get().allowedCommands.contains(normalized);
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
        JOIN_TIMES.remove(uuid);
        LAST_REMINDERS.remove(uuid);
    }

    public static void clearAll() {
        AUTHENTICATED.clear();
        PREMIUM_SESSION.clear();
        JOIN_TIMES.clear();
        LAST_REMINDERS.clear();
    }

    private static void sendJoinPrompt(ServerPlayer player) {
        final String name = name(player);
        final AuthConfig config = AuthConfigs.get();
        if (!AuthStore.hasPassword(name)) {
            Messages.send(player, Messages.info(
                    "Please register with /register <password> <confirm>"));
        } else if (config.preventOtherCase && !AuthStore.nameCaseMatches(name)) {
            Messages.send(player, Messages.warning(
                    "Please login with your originally registered name capitalization: /login <password>"));
        } else {
            Messages.send(player, Messages.info("Please login with /login <password>"));
        }
    }

    private static void sendWelcome(ServerPlayer player) {
        final AuthConfig config = AuthConfigs.get();
        if (!config.useWelcomeMessage || config.welcomeMessage == null
                || config.welcomeMessage.isBlank()) {
            return;
        }
        Messages.send(player, Messages.info(config.welcomeMessage
                .replace("{player}", name(player))));
    }

    private static String name(ServerPlayer player) {
        return player.getScoreboardName();
    }

    private static String ip(ServerPlayer player) {
        final String value = player.getIpAddress();
        return value == null ? "" : value;
    }
}
