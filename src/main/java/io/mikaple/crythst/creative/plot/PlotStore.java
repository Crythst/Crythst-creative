package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.math.Aabb;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Per-level persisted plot metadata. No terrain or chunk generation. */
public final class PlotStore extends SavedData {
    public static final Identifier ID =
            Identifier.fromNamespaceAndPath(CrythstCreative.MOD_ID, "plots");
    public static final int FORMAT_VERSION = 1;

    public static final SavedDataType<PlotStore> TYPE = new SavedDataType<>(
            ID,
            PlotStore::new,
            CompoundTag.CODEC.xmap(PlotStore::new, PlotStore::toTag),
            DataFixTypes.LEVEL);

    private final Map<Long, Plot> plots = new LinkedHashMap<>();
    private long nextId = 1L;

    public PlotStore() {
    }

    private PlotStore(CompoundTag root) {
        final ListTag list = root.getListOrEmpty("Plots");
        long maxId = 0L;
        for (int i = 0; i < list.size(); i++) {
            try {
                final Plot plot = Plot.fromTag(list.getCompoundOrEmpty(i));
                plots.put(plot.id(), plot);
                maxId = Math.max(maxId, plot.id());
            } catch (RuntimeException error) {
                CrythstCreative.LOGGER.warn("Skipping invalid plot entry #{}", i, error);
            }
        }
        nextId = Math.max(1L, maxId + 1L);
        nextId = Math.max(nextId, root.getLongOr("NextId", nextId));
    }

    public CompoundTag toTag() {
        final CompoundTag root = new CompoundTag();
        root.putInt("Version", FORMAT_VERSION);
        root.putLong("NextId", nextId);
        final ListTag list = new ListTag();
        for (Plot plot : plots.values()) {
            list.add(plot.toTag());
        }
        root.put("Plots", list);
        return root;
    }

    public List<Plot> plots() {
        final List<Plot> copy = new ArrayList<>(plots.values());
        copy.sort(Comparator.comparingLong(Plot::id));
        return List.copyOf(copy);
    }

    public Optional<Plot> byId(long id) {
        return Optional.ofNullable(plots.get(id));
    }

    public Optional<Plot> at(net.minecraft.core.BlockPos pos) {
        return plots.values().stream().filter(plot -> plot.contains(pos)).findFirst();
    }

    public Optional<Plot> at(int x, int z) {
        return plots.values().stream()
                .filter(plot -> x >= plot.bounds().west() && x <= plot.bounds().east()
                        && z >= plot.bounds().north() && z <= plot.bounds().south())
                .findFirst();
    }

    public List<Plot> ownedBy(UUID uuid) {
        return plots.values().stream()
                .filter(plot -> plot.isOwner(uuid))
                .sorted(Comparator.comparingLong(Plot::id))
                .toList();
    }

    public List<Plot> ownedBy(UUID uuid, String name) {
        return plots.values().stream()
                .filter(plot -> plot.isOwner(uuid, name))
                .sorted(Comparator.comparingLong(Plot::id))
                .toList();
    }

    public Optional<Plot> overlapping(io.mikaple.crythst.api.world.RegionBounds bounds) {
        return plots.values().stream()
                .filter(plot -> plot.intersects(bounds))
                .findFirst();
    }

    /**
     * Finds a plot whose XZ claim has a positive-area overlap with a
     * world-space box. Shared edges are not treated as overlaps.
     */
    public Optional<Plot> overlapping(Aabb bounds) {
        if (bounds == null) {
            return Optional.empty();
        }
        final Vector3d min = bounds.min();
        final Vector3d max = bounds.max();
        return plots.values().stream()
                .filter(plot -> {
                    final io.mikaple.crythst.api.world.RegionBounds plotBounds = plot.bounds();
                    return plotBounds.west() < max.x
                            && (double) plotBounds.east() + 1.0 > min.x
                            && plotBounds.north() < max.z
                            && (double) plotBounds.south() + 1.0 > min.z;
                })
                .findFirst();
    }

    public Plot create(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                       io.mikaple.crythst.api.world.RegionBounds bounds,
                       UUID owner, String ownerName) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(bounds, "bounds");
        if (overlapping(bounds).isPresent()) {
            throw new IllegalArgumentException("plot overlaps an existing plot");
        }
        final Plot plot = new Plot(nextId++, dimension, bounds, owner, ownerName);
        plots.put(plot.id(), plot);
        setDirty();
        return plot;
    }

    public void remove(long id) {
        if (plots.remove(id) != null) {
            setDirty();
        }
    }

    public void changed() {
        setDirty();
    }

    public int size() {
        return plots.size();
    }
}
