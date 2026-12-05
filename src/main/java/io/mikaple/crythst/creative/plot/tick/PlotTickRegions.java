package io.mikaple.crythst.creative.plot.tick;

import io.mikaple.crythst.api.world.WorldRegion;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.integration.minecraft.world.WorldRuntime;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/** Bridges each plot to Crythst's persistent region tick service. */
public final class PlotTickRegions {
    public static final String PREFIX = "plot.";

    private PlotTickRegions() {
    }

    public static String name(Plot plot) {
        return PREFIX + plot.id();
    }

    public static Optional<WorldRegion> region(ServerLevel level, Plot plot) {
        return WorldRuntime.get(level).region(name(plot));
    }

    /** Creates or updates the persistent Crythst region for one plot. */
    public static WorldRegion sync(ServerLevel level, Plot plot) {
        final WorldRuntime runtime = WorldRuntime.get(level);
        final String name = name(plot);
        final WorldRegion existing = runtime.region(name).orElse(null);
        final WorldRegion region = existing == null
                ? WorldRegion.create(name, level.dimension(), plot.bounds())
                : existing.withBounds(plot.bounds());
        return runtime.put(region);
    }

    public static void remove(ServerLevel level, Plot plot) {
        WorldRuntime.get(level).remove(name(plot));
    }

    /** Ensures every claimed plot has a matching region, e.g. after restart. */
    public static void syncAll(ServerLevel level) {
        for (Plot plot : PlotManager.get(level).store().plots()) {
            sync(level, plot);
        }
    }
}
