package io.mikaple.crythst.creative.gobrush;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HeightmapTest {
    @Test
    void newPresetsStayNormalised() {
        final List<Heightmap> presets = List.of(
                Heightmap.dome(), Heightmap.bowl(), Heightmap.cone(),
                Heightmap.plateau(), Heightmap.ring(), Heightmap.valley(),
                Heightmap.island(), Heightmap.dunes(), Heightmap.bumps(),
                Heightmap.spike(), Heightmap.ramp(), Heightmap.wave(),
                Heightmap.terrace(), Heightmap.diamond(), Heightmap.cube(),
                Heightmap.canyon());
        for (Heightmap preset : presets) {
            for (int z = 0; z <= 8; z++) {
                for (int x = 0; x <= 8; x++) {
                    final float value = preset.sample(x / 8.0, z / 8.0);
                    assertTrue(value >= 0.0F && value <= 1.0F,
                            "out of range value " + value);
                }
            }
        }
    }

    @Test
    void rampAndDiamondPeakArePredictable() {
        assertTrue(Heightmap.ramp().sample(0.0, 0.5) < 0.02F);
        assertTrue(Heightmap.ramp().sample(1.0, 0.5) > 0.98F);
        assertTrue(Heightmap.diamond().sample(0.5, 0.5) > 0.9F);
        assertTrue(Heightmap.dome().sample(0.5, 0.5) > 0.9F);
    }
}
