package io.mikaple.crythst.creative.plot.tick;

import io.mikaple.crythst.creative.core.CreativeModule;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;

/** Keeps Crythst region-tick regions in sync with persisted plots. */
public final class PlotTickModule implements CreativeModule {
    @Override
    public String id() {
        return "plot-tick";
    }

    @Override
    public void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            for (ServerLevel level : server.getAllLevels()) {
                PlotTickRegions.syncAll(level);
            }
        });
    }
}
