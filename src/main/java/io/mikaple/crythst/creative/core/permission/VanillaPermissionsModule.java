package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sends the fake client permission level on join and respawn. */
public final class VanillaPermissionsModule implements CreativeModule {
    private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();

    @Override
    public String id() {
        return "vanilla-permissions";
    }

    @Override
    public void initialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                PENDING.add(handler.player.getUUID()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                PENDING.remove(handler.player.getUUID()));
        // Send one tick after join so vanilla's own permission-level packet
        // cannot overwrite the fake client permission.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING.isEmpty()) {
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (PENDING.remove(player.getUUID())) {
                    VanillaPermissions.sync(player);
                }
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                VanillaPermissions.sync(newPlayer));
    }
}
