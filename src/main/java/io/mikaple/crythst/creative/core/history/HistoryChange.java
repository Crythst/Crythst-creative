package io.mikaple.crythst.creative.core.history;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/** One reversible block change captured before and after an edit. */
public record HistoryChange(
        BlockPos pos,
        BlockState before,
        @Nullable CompoundTag beforeBlockEntity,
        BlockState after,
        @Nullable CompoundTag afterBlockEntity
) {
    public HistoryChange {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
        pos = pos.immutable();
        beforeBlockEntity = beforeBlockEntity == null ? null : beforeBlockEntity.copy();
        afterBlockEntity = afterBlockEntity == null ? null : afterBlockEntity.copy();
    }

    public boolean changed() {
        return !before.equals(after) || beforeBlockEntity != null || afterBlockEntity != null;
    }
}
