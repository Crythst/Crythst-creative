package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Applies one brush stroke through the shared edit/history path. */
public final class BrushEngine {
    private static final int MAX_BLOCKS = 250_000;

    private BrushEngine() {
    }

    public static EditEngine.Result use(ServerPlayer player, ServerLevel level, BlockPos target)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (!CreativeDimensions.isEnabled(level)) {
            throw CommandErrors.DIMENSION_DISABLED.create();
        }
        final CreativeSession session = io.mikaple.crythst.creative.core.session.CreativeSessions
                .get(player);
        final CreativeSession.BrushSettings settings = session.brush();
        if (settings.brushType() == null) {
            throw CommandErrors.BAD_PATTERN.create();
        }
        final Brush brush = BrushRegistry.find(settings.brushType())
                .orElseThrow(CommandErrors.BAD_PATTERN::create);
        final BlockPattern pattern = BlockPattern.parse(settings.pattern() == null
                        ? "minecraft:stone" : settings.pattern(),
                level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK));
        BlockMask mask = null;
        if (settings.mask() != null) {
            mask = BlockMask.parse(settings.mask(),
                    level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK));
        }
        if (session.primaryMask() != null) {
            final BlockMask global = BlockMask.parse(session.primaryMask(),
                    level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK));
            mask = mask == null ? global : mask.and(global);
        }
        if (session.voxelList() != null) {
            final BlockMask list = BlockMask.parse(session.voxelList(),
                    level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK));
            mask = mask == null ? list : mask.and(list);
        }
        final boolean erasing = brush.id().equals("erode") || brush.id().equals("drain");
        final BlockPattern effectivePattern = erasing
                ? BlockPattern.of(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())
                : pattern;
        final List<BlockPos> positions = new ArrayList<>();
        final String brushId = brush.id();
        final boolean usesCenter = brushId.startsWith("cylinder") || brushId.startsWith("c")
                || brushId.equals("clone") || brushId.equals("stencil")
                || brushId.equals("extrude");
        final BlockPos offsetTarget = usesCenter
                ? target.offset(0, settings.size(), 0).immutable()
                : target.immutable();
        final BrushContext context = new BrushContext(player, level, offsetTarget, session,
                pattern, mask, settings.radius(), settings.height(), settings.size());
        brush.forEach(context, (x, y, z) -> {
            if (positions.size() >= MAX_BLOCKS) {
                return false;
            }
            positions.add(new BlockPos(x, y, z));
            return true;
        });
        return EditEngine.applyPositions(session, level, positions, effectivePattern, mask,
                MAX_BLOCKS, "brush " + settings.brushType());
    }
}
