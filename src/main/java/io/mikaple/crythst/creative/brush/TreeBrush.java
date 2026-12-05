package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.core.BlockPos;

/**
 * FastAsyncVoxelSniper-style tree brush.
 *
 * <p>This is the positional brush variant: it stamps a trunk and canopy using
 * the currently selected pattern, so it composes with the normal brush
 * pattern/mask/history path. The {@code /vs tree <type>} command places a
 * vanilla-material tree through the same edit engine.</p>
 */
public final class TreeBrush implements Brush {
    @Override
    public String id() {
        return "tree";
    }

    @Override
    public void forEach(BrushContext context, Shapes.Sink sink) {
        final BlockPos base = context.target();
        final int height = Math.max(4, (int) Math.round(
                context.height() <= 1.0 ? 6.0 : context.height()));
        final int canopyRadius = Math.max(2, (int) Math.round(context.radius() * 0.7));
        for (int i = 0; i < height; i++) {
            if (!sink.accept(base.getX(), base.getY() + i, base.getZ())) {
                return;
            }
        }
        final int canopyBase = base.getY() + height - 2;
        for (int dy = -1; dy <= 2; dy++) {
            final int radius = dy >= 1 ? canopyRadius - 1 : canopyRadius;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius + 1) {
                        continue;
                    }
                    if (!sink.accept(base.getX() + dx, canopyBase + dy,
                            base.getZ() + dz)) {
                        return;
                    }
                }
            }
        }
    }
}
