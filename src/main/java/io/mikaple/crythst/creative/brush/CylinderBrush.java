package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Cylinder/disc brush. A height of one behaves as a flat disc. */
public final class CylinderBrush implements Brush {
    private final boolean hollow;

    public CylinderBrush(boolean hollow) {
        this.hollow = hollow;
    }

    @Override
    public String id() {
        return hollow ? "hcylinder" : "cylinder";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double r = context.radius();
        final int height = Math.max(1, (int) Math.round(context.height()));
        final int half = height / 2;
        final var target = context.target();
        Shapes.cylinder(target.getX() + 0.5, target.getZ() + 0.5, r,
                target.getY() - half, target.getY() + height - 1 - half, hollow, sink);
    }
}
