package io.mikaple.crythst.creative.ezedits;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Shared plumbing for the ezEdits commands that build a target-state map. */
final class EzTargets {
    private EzTargets() {
    }

    static EditEngine.Result apply(CreativeSession session, ServerLevel level,
                                   Map<BlockPos, BlockState> targets, long visited,
                                   String description) {
        if (targets.isEmpty()) {
            return new EditEngine.Result(0, visited, 0, false, 0);
        }
        final List<BlockChange> changes = new ArrayList<>(targets.size());
        for (Map.Entry<BlockPos, BlockState> entry : targets.entrySet()) {
            final BlockState current = level.getBlockState(entry.getKey());
            if (!current.equals(entry.getValue())) {
                changes.add(new BlockChange(entry.getKey(), entry.getValue(), null, current));
            }
        }
        return EditEngine.applyChanges(session, level, changes, visited, 0, false,
                description);
    }

    static int seed(Object... parts) {
        int hash = 0x45D9F3B;
        for (Object part : parts) {
            hash = 31 * hash + (part == null ? 0 : part.hashCode());
        }
        return hash;
    }

    static boolean solidish(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty();
    }
}
