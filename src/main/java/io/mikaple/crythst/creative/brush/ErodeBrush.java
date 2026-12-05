package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;

/** Simplified VoxelSniper erode: remove solid blocks with exposed faces. */
public final class ErodeBrush implements Brush {
    private final boolean melt;

    public ErodeBrush(boolean melt) {
        this.melt = melt;
    }

    @Override
    public String id() {
        return melt ? "melt" : "erode";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final int r = Math.max(1, (int) Math.round(context.radius()));
        final int threshold = Math.max(1, (int) Math.round(context.height()));
        Shapes.sphere(context.target().getX() + 0.5, context.target().getY() + 0.5,
                context.target().getZ() + 0.5, r, r, r, false, (x, y, z) -> {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final boolean solid = !context.level().getBlockState(pos).isAir();
                    if (melt) {
                        if (solid) {
                            return true;
                        }
                        if (exposedNeighbours(context, pos) >= threshold) {
                            return sink.accept(x, y, z);
                        }
                    } else if (solid && exposedNeighbours(context, pos) >= threshold) {
                        return sink.accept(x, y, z);
                    }
                    return true;
                });
    }

    private static int exposedNeighbours(BrushContext context, BlockPos pos) {
        int count = 0;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            if (context.level().getBlockState(pos.relative(direction)).isAir()) {
                count++;
            }
        }
        return count;
    }
}
