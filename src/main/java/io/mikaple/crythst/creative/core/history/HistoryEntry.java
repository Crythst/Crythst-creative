package io.mikaple.crythst.creative.core.history;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;

/** One undoable edit: dimension plus the exact before/after values. */
public record HistoryEntry(ResourceKey<Level> dimension, String description,
                           List<HistoryChange> changes) {
    public HistoryEntry {
        Objects.requireNonNull(dimension, "dimension");
        description = description == null ? "edit" : description;
        changes = List.copyOf(changes);
    }

    public int size() {
        return changes.size();
    }
}
