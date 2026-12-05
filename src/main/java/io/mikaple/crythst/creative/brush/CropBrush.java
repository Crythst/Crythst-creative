package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * Arceon-style crop brush: plants the selected crop pattern on empty farmland
 * blocks inside the brush cylinder.
 */
public final class CropBrush implements Brush {
    @Override
    public String id() {
        return "crop";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double radius = Math.max(1.0, context.radius());
        Shapes.cylinder(context.target().getX() + 0.5, context.target().getZ() + 0.5, radius,
                context.target().getY() - 2, context.target().getY() + 1, false, (x, y, z) -> {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (!context.level().getBlockState(pos).isAir()) {
                        return true;
                    }
                    final BlockPos below = pos.below();
                    final var belowState = context.level().getBlockState(below);
                    if (belowState.is(Blocks.FARMLAND) || belowState.is(Blocks.SOUL_SAND)
                            || belowState.is(Blocks.SAND)) {
                        return sink.accept(x, y, z);
                    }
                    return true;
                });
    }
}
