package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Deliberate exception for the vanilla "headless piston" trick.
 *
 * <p>An extended piston without a head can remove the block in front of it.
 * PlotSquared historically treats this as an unfixable bug, but Crythst
 * Creative keeps the technical behaviour with a strict limit: the piston must
 * be inside a claimed plot and the removed block must be that plot's own
 * boundary wall. Roads and other plots' walls stay protected.</p>
 */
public final class HeadlessPistonBoundary {
    private HeadlessPistonBoundary() {
    }

    public static boolean allows(ServerLevel level, BlockPos pos) {
        if (!CreativeConfigs.get().allowHeadlessPistonBoundaryBreak
                || !PlotWorld.isPlotWorld(level)
                || !PlotWorld.isInfrastructure(level, pos)
                || PlotWorld.kindAtWorld(pos.getX(), pos.getZ(),
                        CreativeConfigs.get().plotWorld) != PlotWorld.Kind.WALL) {
            return false;
        }
        final PlotManager manager = PlotManager.get(level);
        for (Direction direction : Direction.values()) {
            final BlockPos pistonPos = pos.relative(direction);
            final BlockState pistonState = level.getBlockState(pistonPos);
            final Direction facing;
            if (pistonState.getBlock() instanceof PistonBaseBlock
                    && pistonState.getValue(PistonBaseBlock.EXTENDED)) {
                facing = pistonState.getValue(PistonBaseBlock.FACING);
            } else if (pistonState.getBlock() instanceof MovingPistonBlock
                    && level.getBlockEntity(pistonPos) instanceof PistonMovingBlockEntity moving
                    && moving.isSourcePiston() && !moving.isExtending()) {
                // Vanilla replaces the extended piston base with a moving-piston
                // block before it removes the head/wall block. Detect that
                // intermediate state too, otherwise the headless-piston path is
                // never recognized.
                facing = moving.getDirection();
            } else {
                continue;
            }
            if (!pistonPos.relative(facing).equals(pos)) {
                continue;
            }
            if (level.getBlockState(pos).getBlock() instanceof PistonHeadBlock
                    || level.getBlockState(pos).getBlock() instanceof MovingPistonBlock) {
                continue;
            }
            final Plot plot = manager.at(pistonPos).orElse(null);
            if (plot != null && isBoundary(plot, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBoundary(Plot plot, BlockPos pos) {
        final RegionBounds bounds = plot.bounds();
        final int x = pos.getX();
        final int z = pos.getZ();
        final boolean xSide = (x == bounds.west() - 1 || x == bounds.east() + 1)
                && z >= bounds.north() && z <= bounds.south();
        final boolean zSide = (z == bounds.north() - 1 || z == bounds.south() + 1)
                && x >= bounds.west() && x <= bounds.east();
        return xSide || zSide;
    }
}
