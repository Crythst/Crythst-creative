package io.mikaple.crythst.creative.auth;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.mikaple.crythst.creative.CrythstCreative;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent offline accounts and premium-login preferences.
 *
 * <p>Stored in {@code config/crythst/auth.json}. Passwords are salted PBKDF2
 * hashes. Account keys are lower-case player names so an offline UUID and an
 * online UUID resolve to the same account.</p>
 */
public final class AuthStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("crythst").resolve("auth.json");
    private static final Set<String> PREMIUM_SUCCESS = ConcurrentHashMap.newKeySet();
    private static final Set<String> OFFLINE_FALLBACK_USED = ConcurrentHashMap.newKeySet();
    private static Data data;

    private AuthStore() {
    }

    public static final class Account {
        public String passwordHash;
        public String salt;
        public boolean premium;
        public boolean premiumFallbackOnce;
        public String registeredName;
        public String registrationIp;
        public String lastIp;
        public long lastLoginAt;
    }

    public static final class Data {
        public Map<String, Account> accounts = new LinkedHashMap<>();
    }

    public static synchronized boolean hasPassword(String player) {
        final Account account = data().accounts.get(key(player));
        return account != null && account.passwordHash != null && !account.passwordHash.isBlank();
    }

    public static synchronized boolean register(String player, String password) {
        return register(player, password, "");
    }

    public static synchronized boolean register(String player, String password, String ip) {
        final Account account = data().accounts.computeIfAbsent(key(player),
                ignored -> new Account());
        if (account.passwordHash != null && !account.passwordHash.isBlank()) {
            return false;
        }
        account.registeredName = player;
        account.registrationIp = ip;
        account.salt = PasswordHash.newSalt();
        account.passwordHash = PasswordHash.hash(password, account.salt);
        save();
        return true;
    }

    public static synchronized int registrationsFromIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return 0;
        }
        int count = 0;
        for (Account account : data().accounts.values()) {
            if (ip.equals(account.registrationIp)) {
                count++;
            }
        }
        return count;
    }

    public static synchronized boolean nameCaseMatches(String player) {
        final Account account = data().accounts.get(key(player));
        return account == null || account.registeredName == null
                || account.registeredName.equals(player);
    }

    public static synchronized boolean sessionValid(String player, String ip,
                                                    long timeoutMillis) {
        final Account account = data().accounts.get(key(player));
        if (account == null || account.passwordHash == null || account.passwordHash.isBlank()) {
            return false;
        }
        if (timeoutMillis <= 0 || ip == null || ip.isBlank()
                || !ip.equals(account.lastIp) || account.lastLoginAt <= 0) {
            return false;
        }
        return System.currentTimeMillis() - account.lastLoginAt <= timeoutMillis;
    }

    public static synchronized void recordLogin(String player, String ip) {
        final Account account = data().accounts.get(key(player));
        if (account == null) {
            return;
        }
        account.lastIp = ip;
        account.lastLoginAt = System.currentTimeMillis();
        save();
    }

    public static synchronized void clearSession(String player) {
        final Account account = data().accounts.get(key(player));
        if (account == null) {
            return;
        }
        account.lastIp = null;
        account.lastLoginAt = 0L;
        save();
    }

    public static synchronized boolean deleteAccount(String player) {
        if (data().accounts.remove(key(player)) == null) {
            return false;
        }
        save();
        return true;
    }

    public static synchronized boolean setPassword(String player, String password) {
        final Account account = data().accounts.computeIfAbsent(key(player),
                ignored -> new Account());
        if (account.registeredName == null) {
            account.registeredName = player;
        }
        account.salt = PasswordHash.newSalt();
        account.passwordHash = PasswordHash.hash(password, account.salt);
        save();
        return true;
    }

    public static synchronized List<String> accountNames() {
        return data().accounts.entrySet().stream()
                .map(entry -> entry.getValue().registeredName == null
                        ? entry.getKey() : entry.getValue().registeredName)
                .sorted()
                .toList();
    }

    public static synchronized boolean hasAccount(String player) {
        return data().accounts.containsKey(key(player));
    }

    public static synchronized boolean verify(String player, String password) {
        final Account account = data().accounts.get(key(player));
        return account != null && PasswordHash.verify(password, account.salt,
                account.passwordHash);
    }

    public static synchronized boolean changePassword(String player, String oldPassword,
                                                      String newPassword) {
        final Account account = data().accounts.get(key(player));
        if (account == null || !PasswordHash.verify(oldPassword, account.salt,
                account.passwordHash)) {
            return false;
        }
        account.salt = PasswordHash.newSalt();
        account.passwordHash = PasswordHash.hash(newPassword, account.salt);
        save();
        return true;
    }

    public static synchronized boolean isPremium(String player) {
        final Account account = data().accounts.get(key(player));
        return account != null && account.premium;
    }

    public static synchronized boolean setPremium(String player, boolean enabled) {
        final Account account = data().accounts.computeIfAbsent(key(player),
                ignored -> new Account());
        account.premium = enabled;
        account.premiumFallbackOnce = false;
        save();
        return enabled;
    }

    /**
     * Called during the login handshake. Returns true when the connection
     * should use the vanilla online-mode authentication flow.
     */
    public static synchronized boolean shouldForcePremium(String player) {
        final String key = key(player);
        final Account account = data().accounts.get(key);
        if (account == null || !account.premium) {
            return false;
        }
        if (account.premiumFallbackOnce) {
            account.premiumFallbackOnce = false;
            OFFLINE_FALLBACK_USED.add(key);
            save();
            return false;
        }
        return true;
    }

    public static synchronized void markPremiumFailure(String player) {
        final String key = key(player);
        final Account account = data().accounts.get(key);
        if (account != null && account.premium) {
            account.premiumFallbackOnce = true;
            save();
        }
    }

    public static synchronized void markPremiumSuccess(String player) {
        final String key = key(player);
        PREMIUM_SUCCESS.add(key);
        final Account account = data().accounts.get(key);
        if (account != null && account.premiumFallbackOnce) {
            account.premiumFallbackOnce = false;
            save();
        }
    }

    public static boolean consumePremiumSuccess(String player) {
        return PREMIUM_SUCCESS.remove(key(player));
    }

    public static void clearPremiumSuccess(String player) {
        PREMIUM_SUCCESS.remove(key(player));
    }

    public static boolean consumeOfflineFallbackUsed(String player) {
        return OFFLINE_FALLBACK_USED.remove(key(player));
    }

    public static synchronized void clear() {
        data = null;
        PREMIUM_SUCCESS.clear();
        OFFLINE_FALLBACK_USED.clear();
    }

    private static String key(String player) {
        return player == null ? "" : player.trim().toLowerCase(Locale.ROOT);
    }

    private static Data data() {
        if (data != null) {
            return data;
        }
        if (!Files.isRegularFile(PATH)) {
            data = new Data();
            return data;
        }
        try {
            final Data loaded = GSON.fromJson(Files.readString(PATH), Data.class);
            data = loaded == null ? new Data() : loaded;
            if (data.accounts == null) {
                data.accounts = new LinkedHashMap<>();
            }
        } catch (IOException | RuntimeException error) {
            CrythstCreative.LOGGER.warn("Could not read {}; starting with empty accounts",
                    PATH, error);
            data = new Data();
        }
        return data;
    }

    private static void save() {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(data()));
        } catch (IOException error) {
            CrythstCreative.LOGGER.warn("Could not save {}", PATH, error);
        }
    }
}
