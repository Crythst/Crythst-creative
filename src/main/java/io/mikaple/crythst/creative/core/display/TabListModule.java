package io.mikaple.crythst.creative.core.display;

import io.mikaple.crythst.creative.core.CreativeModule;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Sends the configured TAB list header/footer and refreshes live metrics. */
public final class TabListModule implements CreativeModule {
    private static int ticker;

    @Override
    public String id() {
        return "tab-list";
    }

    @Override
    public void initialize() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                send(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticker % 20 != 0) {
                return;
            }
            final CreativeConfig config = CreativeConfigs.get();
            if (!config.tabListEnabled) {
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                send(player, server, config);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ticker = 0);
    }

    private static void send(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) {
            return;
        }
        final CreativeConfig config = CreativeConfigs.get();
        if (!config.tabListEnabled) {
            return;
        }
        send(player, player.level().getServer(), config);
    }

    private static void send(ServerPlayer player, MinecraftServer server,
                             CreativeConfig config) {
        player.connection.send(new ClientboundTabListPacket(
                ServerDisplay.header(config, server, player),
                ServerDisplay.footer(config, server, player)));
    }
}
