package io.mikaple.crythst.creative.ezedits;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EzNoiseTest {
    @Test
    void hashIsStableAndInRange() {
        final int first = EzNoise.hash(12, -4, 987, 42);
        final int second = EzNoise.hash(12, -4, 987, 42);
        assertEquals(first, second);
        final double value = EzNoise.hash01(12, -4, 987, 42);
        assertTrue(value >= 0.0 && value < 1.0);
        assertNotEquals(EzNoise.hash01(12, -4, 987, 42),
                EzNoise.hash01(12, -4, 987, 43));
    }

    @Test
    void valueNoiseIsDeterministicAndBounded() {
        final double a = EzNoise.value2(3.25, -7.5, 7);
        final double b = EzNoise.value2(3.25, -7.5, 7);
        assertEquals(a, b);
        assertTrue(a >= 0.0 && a <= 1.0);
        final double three = EzNoise.value3(-1.2, 4.7, 9.1, 7);
        assertTrue(three >= 0.0 && three <= 1.0);
        assertEquals(three, EzNoise.value3(-1.2, 4.7, 9.1, 7));
    }

    @Test
    void fbmStaysNormalised() {
        for (int i = 0; i < 50; i++) {
            final double value = EzNoise.fbm2(i * 0.37, i * -0.11, 4, 99);
            assertTrue(value >= 0.0 && value <= 1.0, "fbm2 out of range: " + value);
            final double volume = EzNoise.fbm3(i * 0.19, i * 0.07, i * -0.23, 3, 99);
            assertTrue(volume >= 0.0 && volume <= 1.0, "fbm3 out of range: " + volume);
        }
    }

    @Test
    void voronoiCellIsDeterministicForNegativeCoordinates() {
        final double first = EzNoise.voronoiCell3(-4.2, 8.9, -0.4, 13);
        assertEquals(first, EzNoise.voronoiCell3(-4.2, 8.9, -0.4, 13));
        assertTrue(first >= 0.0 && first < 1.0);
    }

    @Test
    void cellHashGroupsWholeCells() {
        final double cell = EzNoise.cellHash(4, 5, 6, 4.0, 3);
        assertEquals(cell, EzNoise.cellHash(5, 7, 6, 4.0, 3));
        assertNotEquals(cell, EzNoise.cellHash(-1, 5, 6, 4.0, 3));
    }

    @Test
    void paletteIndexClampsBothEnds() {
        assertEquals(0, EzNoise.paletteIndex(0.0, 4));
        assertEquals(0, EzNoise.paletteIndex(-2.0, 4));
        assertEquals(3, EzNoise.paletteIndex(1.0, 4));
        assertEquals(3, EzNoise.paletteIndex(9.0, 4));
        assertEquals(0, EzNoise.paletteIndex(0.4, 1));
    }
}
