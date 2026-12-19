package io.mikaple.crythst.creative.essential;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerScaleTest {
    @Test
    void exposesVanillaScaleAttributeBounds() {
        assertEquals(1.0D, PlayerScale.DEFAULT);
        assertTrue(PlayerScale.MIN > 0.0D);
        assertTrue(PlayerScale.MAX > PlayerScale.MIN);
    }
}
