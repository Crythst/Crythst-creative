package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Arceon-style vine brush: places vines on exposed block faces within the
 * brush volume. Use {@code minecraft:vine} as the brush pattern.
 */
public final class VineBrush implements Brush {
    @Override
    public String id() {
        return "vine";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double radius = Math.max(1.0, context.radius());
        final double vertical = Math.max(1.0, radius * Math.max(0.5, context.height()));
        Shapes.sphere(context.target().getX() + 0.5, context.target().getY() + 0.5,
                context.target().getZ() + 0.5, radius, vertical, radius, false,
                (x, y, z) -> {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (!context.level().getBlockState(pos).isAir()) {
                        return true;
                    }
                    if (hasSolidNeighbour(context, pos)) {
                        return sink.accept(x, y, z);
                    }
                    return true;
                });
    }

    private static boolean hasSolidNeighbour(BrushContext context, BlockPos pos) {
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            final BlockState state = context.level().getBlockState(pos.relative(direction));
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced()) {
                return true;
            }
        }
        return false;
    }
}
