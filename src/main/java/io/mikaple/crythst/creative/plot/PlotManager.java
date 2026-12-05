package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Cached facade over one level's {@link PlotStore}. */
public final class PlotManager {
    private static final Map<ServerLevel, PlotManager> CACHE = new IdentityHashMap<>();

    private final ServerLevel level;
    private PlotStore store;

    private PlotManager(ServerLevel level) {
        this.level = level;
    }

    public static PlotManager get(ServerLevel level) {
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(level, PlotManager::new);
        }
    }

    public static void evict(ServerLevel level) {
        synchronized (CACHE) {
            CACHE.remove(level);
        }
    }

    public static void clear() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    public ServerLevel level() {
        return level;
    }

    public PlotStore store() {
        if (store == null) {
            store = level.getDataStorage().computeIfAbsent(PlotStore.TYPE);
        }
        return store;
    }

    public Optional<Plot> at(BlockPos pos) {
        return store().at(pos);
    }

    public Optional<Plot> at(int x, int z) {
        return store().at(x, z);
    }

    public Plot claim(RegionBounds bounds, UUID owner, String ownerName) {
        return store().create(level.dimension(), bounds, owner, ownerName);
    }

    public void delete(long id) {
        store().remove(id);
    }

    public void changed() {
        store().changed();
    }
}
