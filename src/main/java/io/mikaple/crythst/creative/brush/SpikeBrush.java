package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Arceon-style spike: a cone with the point above the target. */
public final class SpikeBrush implements Brush {
    @Override
    public String id() {
        return "spike";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double radius = Math.max(1.0, context.radius());
        final int height = Math.max(1, (int) Math.round(
                context.height() <= 0 ? radius : context.height()));
        Shapes.cone(context.target().getX() + 0.5, context.target().getZ() + 0.5,
                radius, context.target().getY(), height, false, sink);
    }
}
