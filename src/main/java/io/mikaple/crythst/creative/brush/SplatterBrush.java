package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** VoxelSniper-style random splatter inside a sphere. */
public final class SplatterBrush implements Brush {
    @Override
    public String id() {
        return "splatter";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double r = context.radius();
        final double chance = Math.clamp(context.height() / 10.0, 0.05, 1.0);
        Shapes.sphere(context.target().getX() + 0.5, context.target().getY() + 0.5,
                context.target().getZ() + 0.5, r, r, r, false, (x, y, z) ->
                        context.level().getRandom().nextDouble() <= chance
                                && sink.accept(x, y, z));
    }
}
