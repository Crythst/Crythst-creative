package io.mikaple.crythst.creative.core.session;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-thread registry of player creative state. */
public final class CreativeSessions {
    private static final Map<UUID, CreativeSession> SESSIONS = new HashMap<>();

    private CreativeSessions() {
    }

    public static CreativeSession get(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), CreativeSession::new);
    }

    public static CreativeSession get(UUID uuid) {
        return SESSIONS.computeIfAbsent(uuid, CreativeSession::new);
    }

    public static void remove(UUID uuid) {
        SESSIONS.remove(uuid);
    }

    public static void clear() {
        SESSIONS.clear();
    }
}
