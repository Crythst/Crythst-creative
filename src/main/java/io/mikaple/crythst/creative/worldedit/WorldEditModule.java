package io.mikaple.crythst.creative.worldedit;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import io.mikaple.crythst.creative.core.session.CreativeSessions;

/** Registers WorldEdit-style commands, the wand and selection listeners. */
public final class WorldEditModule implements CreativeModule {
    @Override
    public String id() {
        return "worldedit";
    }

    @Override
    public void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                WorldEditCommands.register(dispatcher));
        UseBlockCallback.EVENT.register(SelectionWand::useBlock);
        AttackBlockCallback.EVENT.register(SelectionWand::attackBlock);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                CreativeSessions.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> CreativeSessions.clear());
    }
}
