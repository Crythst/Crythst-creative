package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** Cube brush used by GoBrush and VoxelSniper's voxel brush. */
public final class CubeBrush implements Brush {
    private final boolean hollow;

    public CubeBrush(boolean hollow) {
        this.hollow = hollow;
    }

    @Override
    public String id() {
        return hollow ? "hcube" : "cube";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final int r = Math.max(1, (int) Math.round(context.radius()));
        final var target = context.target();
        Shapes.cuboid(target.offset(-r, -r, -r), target.offset(r, r, r), hollow, sink);
    }
}
