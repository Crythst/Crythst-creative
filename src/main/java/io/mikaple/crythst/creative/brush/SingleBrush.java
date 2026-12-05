package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Single-block brush. */
public final class SingleBrush implements Brush {
    @Override
    public String id() {
        return "single";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        sink.accept(context.target().getX(), context.target().getY(), context.target().getZ());
    }
}
