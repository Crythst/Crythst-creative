package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.math.Aabb;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlotPhysicsBoundsTest {
    private static final double EPSILON = 1.0e-9;
    private static final RegionBounds PLOT = RegionBounds.xzOnly(0, 0, 9, 9);

    @Test
    void bodyAlreadyInsideNeedsNoCorrection() {
        assertNull(PlotPhysicsBounds.horizontalCorrection(
                box(1, 0, 1, 2, 2, 2), PLOT));
    }

    @Test
    void bodyCrossingWestEdgeIsPushedBack() {
        final Vector3d correction = PlotPhysicsBounds.horizontalCorrection(
                box(-1, 0, 1, 1, 2, 2), PLOT);
        assertNotNull(correction);
        assertEquals(1.0, correction.x, EPSILON);
        assertEquals(0.0, correction.z, EPSILON);
    }

    @Test
    void bodyCrossingEastEdgeIsPushedBack() {
        final Vector3d correction = PlotPhysicsBounds.horizontalCorrection(
                box(9, 0, 1, 11, 2, 2), PLOT);
        assertNotNull(correction);
        assertEquals(-1.0, correction.x, EPSILON);
        assertEquals(0.0, correction.z, EPSILON);
    }

    @Test
    void bodyCrossingBothAxesIsCorrectedTogether() {
        final Vector3d correction = PlotPhysicsBounds.horizontalCorrection(
                box(-1, 0, 9, 1, 2, 11), PLOT);
        assertNotNull(correction);
        assertEquals(1.0, correction.x, EPSILON);
        assertEquals(-1.0, correction.z, EPSILON);
    }

    @Test
    void bodyWiderThanPlotIsNotClamped() {
        assertNull(PlotPhysicsBounds.horizontalCorrection(
                box(-1, 0, -1, 11, 2, 11), PLOT));
    }

    private static Aabb box(double minX, double minY, double minZ,
                            double maxX, double maxY, double maxZ) {
        return new Aabb(new Vector3d(minX, minY, minZ), new Vector3d(maxX, maxY, maxZ));
    }
}
