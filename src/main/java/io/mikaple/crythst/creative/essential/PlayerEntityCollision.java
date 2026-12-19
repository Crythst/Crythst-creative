package io.mikaple.crythst.creative.essential;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player player/entity collision switch.
 *
 * <p>Collision is disabled by default. The enabled set mirrors the persistent
 * setting in {@code essential.json} for online players.</p>
 */
public final class PlayerEntityCollision {
    private static final Set<UUID> ENABLED = ConcurrentHashMap.newKeySet();

    private PlayerEntityCollision() {
    }

    public static void onJoin(ServerPlayer player) {
        if (EssentialStore.entityCollision(player.getScoreboardName())) {
            ENABLED.add(player.getUUID());
        } else {
            ENABLED.remove(player.getUUID());
        }
        sync(player);
    }

    public static boolean enabled(ServerPlayer player) {
        return player != null && ENABLED.contains(player.getUUID());
    }

    /** Non-player entities always keep their normal collision behaviour. */
    public static boolean enabled(Entity entity) {
        return !(entity instanceof ServerPlayer player) || enabled(player);
    }

    public static boolean enabled(Entity first, Entity second) {
        return enabled(first) && enabled(second);
    }

    public static boolean set(ServerPlayer player, boolean value) {
        if (value) {
            ENABLED.add(player.getUUID());
        } else {
            ENABLED.remove(player.getUUID());
        }
        EssentialStore.setEntityCollision(player.getScoreboardName(), value);
        sync(player);
        return value;
    }

    public static boolean toggle(ServerPlayer player) {
        return set(player, !enabled(player));
    }

    public static void clear(UUID uuid) {
        ENABLED.remove(uuid);
    }

    public static void clearAll() {
        ENABLED.clear();
    }

    private static void sync(ServerPlayer player) {
        // Force the next movement/entity tick to re-evaluate pushes and
        // collision boxes without leaving any stale server-side state.
        player.noPhysics = player.isSpectator();
    }
}
