package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Sphere/ball brush; the same class serves Axiom and VoxelSniper aliases. */
public final class SphereBrush implements Brush {
    private final boolean hollow;

    public SphereBrush(boolean hollow) {
        this.hollow = hollow;
    }

    @Override
    public String id() {
        return hollow ? "hsphere" : "sphere";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double r = context.radius();
        final var target = context.target();
        Shapes.sphere(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                r, r * Math.max(0.05, context.height()), r, hollow, sink);
    }
}
