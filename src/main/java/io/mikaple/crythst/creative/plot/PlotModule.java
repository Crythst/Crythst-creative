package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.worldgen.WorldGenRegistry;
import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Plot metadata, flags and protection; no world generation. */
public final class PlotModule implements CreativeModule {
    @Override
    public String id() {
        return "plot";
    }

    @Override
    public void initialize() {
        WorldGenRegistry.registerIfAbsent(PlotWorld.GENERATOR_ID, PlotWorldGenerator.FACTORY);
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> {
            PlotCommands.register(dispatcher);
            PlotSubtickCommands.register(dispatcher);
            FlyCommand.register(dispatcher);
        });
        PlotProtection.register();
        PlotSubtickBreakpoints.registerEvents();
        if (io.mikaple.crythst.creative.core.compat.QuasarSupport.available()) {
            PlotPhysicsBounds.register();
        }
        int[] ticker = {0};
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PlotPlayerRuntime.tick(server, server.getPlayerList().getPlayers());
            if (++ticker[0] % 20 == 0) {
                PlotFlagRuntime.tick(server.getPlayerList().getPlayers());
            }
        });
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
                PlotPlayerRuntime.allowChat(sender, message.signedContent()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PlotFlagRuntime.clear(handler.player.getUUID());
            PlotPlayerRuntime.clear(handler.player.getUUID());
        });
        ServerLevelEvents.UNLOAD.register((server, level) -> {
            if (io.mikaple.crythst.creative.core.compat.QuasarSupport.available()) {
                PlotPhysicsBounds.evict(level);
            }
            PlotManager.evict(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PlotManager.clear();
            PlotFlagRuntime.clearAll();
            PlotPlayerRuntime.clearAll();
            if (io.mikaple.crythst.creative.core.compat.QuasarSupport.available()) {
                PlotPhysicsBounds.clear();
            }
        });
    }
}
