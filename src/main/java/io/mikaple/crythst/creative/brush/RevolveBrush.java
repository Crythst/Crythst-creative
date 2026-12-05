package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/**
 * Arceon-style revolve brush: revolves the brush profile around the target's
 * vertical axis, producing a torus. Radius controls the ring size and height
 * controls the tube thickness.
 */
public final class RevolveBrush implements Brush {
    @Override
    public String id() {
        return "revolve";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final double major = Math.max(1.0, context.radius());
        final double minor = Math.max(0.5, Math.min(4.0, context.height()));
        final double centerX = context.target().getX() + 0.5;
        final double centerY = context.target().getY() + 0.5;
        final double centerZ = context.target().getZ() + 0.5;
        final int extent = (int) Math.ceil(major + minor);
        final double inner = Math.max(0.0, major - minor);
        final double outer = major + minor;
        for (int dy = -extent; dy <= extent; dy++) {
            for (int dz = -extent; dz <= extent; dz++) {
                for (int dx = -extent; dx <= extent; dx++) {
                    final double horizontal = Math.sqrt((double) dx * dx + (double) dz * dz);
                    if (horizontal < inner || horizontal > outer) {
                        continue;
                    }
                    final double ring = horizontal - major;
                    if (ring * ring + (double) dy * dy > minor * minor) {
                        continue;
                    }
                    if (!sink.accept((int) Math.floor(centerX) + dx,
                            (int) Math.floor(centerY) + dy,
                            (int) Math.floor(centerZ) + dz)) {
                        return;
                    }
                }
            }
        }
    }
}
