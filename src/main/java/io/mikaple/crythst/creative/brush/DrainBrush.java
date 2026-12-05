package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Drain/erase brush: positions are filled with air by BrushEngine. */
public final class DrainBrush implements Brush {
    @Override
    public String id() {
        return "drain";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double r = context.radius();
        Shapes.sphere(context.target().getX() + 0.5, context.target().getY() + 0.5,
                context.target().getZ() + 0.5, r, Math.max(1.0, context.height()), r, false, sink);
    }
}
