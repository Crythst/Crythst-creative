package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Immutable per-use brush context. Brush implementations only generate
 * positions; {@link BrushEngine} owns pattern/mask/history handling.
 */
public record BrushContext(
        ServerPlayer player,
        ServerLevel level,
        BlockPos target,
        CreativeSession session,
        BlockPattern pattern,
        @Nullable BlockMask mask,
        double radius,
        double height,
        int size
) {
}
