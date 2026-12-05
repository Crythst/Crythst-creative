package io.mikaple.crythst.creative.brush;

import io.mikaple.crythst.creative.core.shape.Shapes;

/** A reusable brush shape. Implementations never write to the world. */
public interface Brush {
    String id();

    /**
     * Reports positions for one use. Return {@code false} from the sink to stop.
     * Default implementation adapts the lambda-friendly signature.
     */
    void forEach(BrushContext context, Shapes.Sink sink);

    default boolean isAliasOf(String name) {
        return id().equalsIgnoreCase(name);
    }
}
