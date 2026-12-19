package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sends the fake client permission level on join, respawn and cooldown unlock. */
public final class VanillaPermissionsModule implements CreativeModule {
    private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Boolean> ACCESS = new ConcurrentHashMap<>();

    @Override
    public String id() {
        return "vanilla-permissions";
    }

    @Override
    public void initialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            final UUID uuid = handler.player.getUUID();
            PENDING.add(uuid);
            ACCESS.put(uuid, NewPlayerCooldown.hasFullAccess(handler.player));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PENDING.remove(handler.player.getUUID());
            ACCESS.remove(handler.player.getUUID());
        });
        // Send one tick after join so vanilla's own permission-level packet
        // cannot overwrite the fake client permission. Also refresh the
        // command tree and client permissions when a new player's 50h
        // cooling-off period completes.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                final UUID uuid = player.getUUID();
                final boolean now = NewPlayerCooldown.hasFullAccess(player);
                final Boolean previous = ACCESS.put(uuid, now);
                if (PENDING.remove(uuid)) {
                    VanillaPermissions.sync(player);
                } else if (Boolean.FALSE.equals(previous) && now) {
                    VanillaPermissions.sync(player);
                    server.getCommands().sendCommands(player);
                }
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                VanillaPermissions.sync(newPlayer));
    }
}
