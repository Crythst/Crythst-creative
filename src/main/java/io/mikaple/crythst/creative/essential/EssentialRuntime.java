package io.mikaple.crythst.creative.essential;

import io.mikaple.crythst.creative.essential.EssentialStore.StoredLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** In-memory Essentials state: /back, teleport requests and AFK. */
public final class EssentialRuntime {
    private static final Map<UUID, StoredLocation> BACK = new HashMap<>();
    private static final Map<UUID, TpaRequest> REQUESTS = new HashMap<>();
    private static final Set<UUID> AFK = new HashSet<>();
    private static final Set<UUID> GOD = new HashSet<>();

    private EssentialRuntime() {
    }

    public record TpaRequest(UUID requester, String requesterName, long expiresAt,
                             boolean here) {
        boolean expired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    public static void recordBack(ServerPlayer player) {
        BACK.put(player.getUUID(), StoredLocation.of(player));
    }

    public static void recordDeath(ServerPlayer player) {
        BACK.put(player.getUUID(), StoredLocation.of(player));
    }

    public static Optional<StoredLocation> back(ServerPlayer player) {
        return Optional.ofNullable(BACK.get(player.getUUID()));
    }

    public static boolean teleport(ServerPlayer player, StoredLocation location) {
        final MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        final Optional<ServerLevel> targetLevel = location.level(server);
        if (targetLevel.isEmpty()) {
            return false;
        }
        recordBack(player);
        return player.teleportTo(targetLevel.get(), location.x(), location.y(),
                location.z(), Set.of(), location.yaw(), location.pitch(), false);
    }

    public static void request(ServerPlayer requester, ServerPlayer target,
                               boolean here, int timeoutSeconds) {
        REQUESTS.put(target.getUUID(), new TpaRequest(requester.getUUID(),
                requester.getScoreboardName(),
                System.currentTimeMillis() + Math.max(1, timeoutSeconds) * 1000L, here));
    }

    public static Optional<TpaRequest> requestFor(ServerPlayer target) {
        final TpaRequest request = REQUESTS.get(target.getUUID());
        if (request == null) {
            return Optional.empty();
        }
        if (request.expired()) {
            REQUESTS.remove(target.getUUID());
            return Optional.empty();
        }
        return Optional.of(request);
    }

    public static boolean deny(ServerPlayer target) {
        return REQUESTS.remove(target.getUUID()) != null;
    }

    public static void clearRequest(ServerPlayer target) {
        REQUESTS.remove(target.getUUID());
    }

    public static void tick(MinecraftServer server) {
        final long now = System.currentTimeMillis();
        REQUESTS.entrySet().removeIf(entry -> {
            if (entry.getValue().expiresAt() >= now) {
                return false;
            }
            final ServerPlayer target = server.getPlayerList().getPlayer(entry.getKey());
            if (target != null) {
                final ServerPlayer requester = server.getPlayerList()
                        .getPlayer(entry.getValue().requester());
                if (requester != null) {
                    requester.sendSystemMessage(io.mikaple.crythst.creative.core.message.Messages
                            .info("Teleport request to " + target.getScoreboardName()
                                    + " expired"));
                }
            }
            return true;
        });
    }

    public static boolean toggleAfk(ServerPlayer player) {
        if (!AFK.add(player.getUUID())) {
            AFK.remove(player.getUUID());
            return false;
        }
        return true;
    }

    public static boolean isAfk(ServerPlayer player) {
        return AFK.contains(player.getUUID());
    }

    private static final ThreadLocal<UUID> SUICIDE = new ThreadLocal<>();

    public static boolean isGod(ServerPlayer player) {
        return GOD.contains(player.getUUID());
    }

    /**
     * Kills the player through the normal death path, bypassing god mode and
     * plot damage-deny flags only for this single self-inflicted hit.
     */
    public static void suicide(ServerPlayer player) {
        final UUID previous = SUICIDE.get();
        SUICIDE.set(player.getUUID());
        try {
            player.kill(player.level());
        } finally {
            if (previous == null) {
                SUICIDE.remove();
            } else {
                SUICIDE.set(previous);
            }
        }
    }

    public static boolean isSuiciding(ServerPlayer player) {
        final UUID uuid = SUICIDE.get();
        return uuid != null && uuid.equals(player.getUUID());
    }

    public static boolean toggleGod(ServerPlayer player) {
        final boolean enabled = !GOD.contains(player.getUUID());
        setGod(player, enabled);
        return enabled;
    }

    public static void setGod(ServerPlayer player, boolean enabled) {
        if (enabled) {
            GOD.add(player.getUUID());
        } else {
            GOD.remove(player.getUUID());
        }
        EssentialStore.setGod(player.getUUID().toString(), enabled);
    }

    public static void loadGod(ServerPlayer player) {
        if (EssentialStore.god(player.getUUID().toString())) {
            GOD.add(player.getUUID());
        }
    }

    public static void clear(UUID uuid) {
        BACK.remove(uuid);
        REQUESTS.remove(uuid);
        REQUESTS.entrySet().removeIf(entry -> entry.getValue().requester().equals(uuid));
        AFK.remove(uuid);
        GOD.remove(uuid);
    }

    public static void clearAll() {
        BACK.clear();
        REQUESTS.clear();
        AFK.clear();
        GOD.clear();
    }
}
