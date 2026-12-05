package io.mikaple.crythst.creative.gobrush;

import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies a GoBrush heightmap by pushing or pulling the existing surface.
 *
 * <p>No GoBrush assets are bundled. Built-ins are procedural and user images
 * are read from the config directory.</p>
 */
public final class GoBrushEngine {
    private static final int MAX_BLOCKS = 250_000;

    private GoBrushEngine() {
    }

    public static EditEngine.Result apply(ServerPlayer player, ServerLevel level, BlockPos target)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (!CreativeDimensions.isEnabled(level)) {
            throw CommandErrors.DIMENSION_DISABLED.create();
        }
        final CreativeSession session = CreativeSessions.get(player);
        final GoBrushSettings settings = session.goBrush();
        final Heightmap map = HeightmapRegistry.find(settings.brush())
                .orElseGet(Heightmap::sphere);
        final int size = settings.size() % 2 == 0 ? settings.size() + 1 : settings.size();
        final int half = size / 2;
        final int centerSurface = surfaceY(level, target.getX(), target.getZ());
        final BlockState material = materialAt(level, target.getX(), centerSurface, target.getZ());
        final boolean up = settings.directionUp();
        final BlockPattern pattern = up ? BlockPattern.of(material)
                : BlockPattern.of(Blocks.AIR.defaultBlockState());
        final Direction facing = player.getDirection();
        final List<BlockPos> positions = new ArrayList<>();

        for (int dz = -half; dz <= half; dz++) {
            for (int dx = -half; dx <= half; dx++) {
                final int worldX = target.getX() + dx;
                final int worldZ = target.getZ() + dz;
                final double u = (dx + half + 0.5) / size;
                final double v = (dz + half + 0.5) / size;
                final double[] rotated = settings.autoRotate() ? rotate(u, v, facing) : new double[]{u, v};
                final float grey = map.sample(rotated[0], rotated[1]);
                final int height = Math.round(grey * settings.intensity());
                if (height <= 0) {
                    continue;
                }
                final int surface = settings.flat() ? centerSurface
                        : surfaceY(level, worldX, worldZ);
                if (up) {
                    for (int i = 1; i <= height; i++) {
                        add(positions, level, worldX, surface + i, worldZ);
                    }
                } else {
                    for (int i = 0; i < height; i++) {
                        add(positions, level, worldX, surface - i, worldZ);
                    }
                }
                if (positions.size() >= MAX_BLOCKS) {
                    break;
                }
            }
        }
        return EditEngine.applyPositions(session, level, positions, pattern, null, MAX_BLOCKS,
                "gobrush " + settings.brush());
    }

    private static void add(List<BlockPos> positions, ServerLevel level, int x, int y, int z) {
        final BlockPos pos = new BlockPos(x, y, z);
        if (!level.isOutsideBuildHeight(pos)) {
            positions.add(pos);
        }
    }

    private static int surfaceY(ServerLevel level, int x, int z) {
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
    }

    private static BlockState materialAt(ServerLevel level, int x, int y, int z) {
        final BlockState state = level.getBlockState(new BlockPos(x, y, z));
        return state.isAir() ? Blocks.STONE.defaultBlockState() : state;
    }

    private static double[] rotate(double u, double v, Direction direction) {
        return switch (direction) {
            case EAST -> new double[]{1.0 - v, u};
            case SOUTH -> new double[]{1.0 - u, 1.0 - v};
            case WEST -> new double[]{v, 1.0 - u};
            default -> new double[]{u, v};
        };
    }
}
