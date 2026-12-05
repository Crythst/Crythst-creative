package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;

/** VoxelSniper-style overlay: write on the top exposed surface. */
public final class OverlayBrush implements Brush {
    private final boolean under;

    public OverlayBrush(boolean under) {
        this.under = under;
    }

    @Override
    public String id() {
        return under ? "under" : "over";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final BlockPos center = context.target();
        final int r = Math.max(1, (int) Math.round(context.radius()));
        final int depth = Math.max(1, (int) Math.round(context.height()));
        final int minY = under ? center.getY() - r : center.getY() - r;
        final int maxY = center.getY() + r;
        Shapes.cylinder(center.getX() + 0.5, center.getZ() + 0.5, r, minY, maxY, false,
                (x, y, z) -> {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final boolean solid = !context.level().getBlockState(pos).isAir();
                    if (under) {
                        if (!solid || !context.level().getBlockState(pos.below()).isAir()) {
                            return true;
                        }
                        for (int i = 1; i <= depth; i++) {
                            if (!sink.accept(x, y - i, z)) {
                                return false;
                            }
                        }
                    } else {
                        if (!solid || !context.level().getBlockState(pos.above()).isAir()) {
                            return true;
                        }
                        for (int i = 1; i <= depth; i++) {
                            if (!sink.accept(x, y + i, z)) {
                                return false;
                            }
                        }
                    }
                    return true;
                });
    }
}
