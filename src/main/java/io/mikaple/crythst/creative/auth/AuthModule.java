package io.mikaple.crythst.creative.auth;

import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.message.Messages;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Offline password login and optional per-account premium login. */
public final class AuthModule implements CreativeModule {
    @Override
    public String id() {
        return "auth";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) ->
                AuthCommands.register(dispatcher));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                AuthService.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                AuthService.onQuit(handler.player));
        int[] ticker = {0};
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticker[0] % 20 == 0) {
                AuthService.tick(server);
            }
        });
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            if (AuthService.isAuthenticated(sender) || AuthConfigs.get().allowChat) {
                return true;
            }
            Messages.send(sender, Messages.error("Please login or register before chatting"));
            return false;
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            AuthService.clearAll();
            AuthStore.clear();
            ticker[0] = 0;
        });
    }
}
