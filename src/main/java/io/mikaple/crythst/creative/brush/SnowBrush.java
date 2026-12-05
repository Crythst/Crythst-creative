package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;

/** Adds a snow layer on top of the terrain surface in a cylinder. */
public final class SnowBrush implements Brush {
    @Override
    public String id() {
        return "snow";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double r = context.radius();
        Shapes.cylinder(context.target().getX() + 0.5, context.target().getZ() + 0.5, r,
                context.target().getY() - 2, context.target().getY() + 2, false, (x, y, z) -> {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (context.level().getBlockState(pos).isAir()
                            && !context.level().getBlockState(pos.below()).isAir()) {
                        return sink.accept(x, y, z);
                    }
                    return true;
                });
    }
}
