package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;
import net.minecraft.util.RandomSource;

/**
 * Arceon-style spike brush. One cone is a classic spike; a size greater than
 * one scatters several smaller spikes around the target.
 */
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
        final int count = Math.max(1, context.size());
        if (count == 1) {
            Shapes.cone(context.target().getX() + 0.5, context.target().getZ() + 0.5,
                    radius, context.target().getY(), height, false, sink);
            return;
        }
        final RandomSource random = context.level().getRandom();
        final double spread = Math.max(1.0, radius * 0.75);
        final double spikeRadius = Math.max(1.0, radius * 0.4);
        for (int i = 0; i < count; i++) {
            final double angle = random.nextDouble() * Math.PI * 2.0;
            final double distance = random.nextDouble() * spread;
            final int x = context.target().getX() + (int) Math.round(Math.cos(angle) * distance);
            final int z = context.target().getZ() + (int) Math.round(Math.sin(angle) * distance);
            final int spikeHeight = Math.max(1, height - random.nextInt(Math.max(1, height / 2)));
            if (!Shapes.cone(x + 0.5, z + 0.5, spikeRadius, context.target().getY(),
                    spikeHeight, false, sink)) {
                return;
            }
        }
    }
}
