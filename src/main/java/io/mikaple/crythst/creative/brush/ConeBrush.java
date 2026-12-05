package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Vertical cone brush. */
public final class ConeBrush implements Brush {
    @Override
    public String id() {
        return "cone";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final int height = Math.max(1, (int) Math.round(context.height()));
        final var target = context.target();
        Shapes.cone(target.getX() + 0.5, target.getZ() + 0.5, context.radius(),
                target.getY(), height, false, sink);
    }
}
