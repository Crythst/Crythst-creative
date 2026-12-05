package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.worldgen.WorldGenRegistry;
import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/** Plot metadata, flags and protection; no world generation. */
public final class PlotModule implements CreativeModule {
    @Override
    public String id() {
        return "plot";
    }

    @Override
    public void initialize() {
        WorldGenRegistry.registerIfAbsent(PlotWorld.GENERATOR_ID, PlotWorldGenerator.FACTORY);
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                PlotCommands.register(dispatcher));
        PlotProtection.register();
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PlotManager.clear());
    }
}
