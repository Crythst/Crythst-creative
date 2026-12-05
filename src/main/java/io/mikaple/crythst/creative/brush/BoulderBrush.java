package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Arceon-style noisy boulder brush. */
public final class BoulderBrush implements Brush {
    @Override
    public String id() {
        return "boulder";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double radius = Math.max(1.0, context.radius());
        final double vertical = radius * Math.max(0.05, context.height());
        Shapes.sphere(context.target().getX() + 0.5, context.target().getY() + 0.5,
                context.target().getZ() + 0.5, radius, vertical, radius, false,
                (x, y, z) -> context.level().getRandom().nextDouble() < 0.72
                        && sink.accept(x, y, z));
    }
}
