package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlotClaimLimitsTest {
    private static final long HOUR_TICKS = 20L * 3600L;

    @Test
    void defaultsGiveOnePlotBeforeTwentyHoursAndFiveAfter() {
        final CreativeConfig.PlotWorld settings = new CreativeConfig.PlotWorld();
        assertEquals(5, settings.plotLimit);
        assertEquals(1, settings.newPlayerPlotLimit);
        assertEquals(20, settings.playtimeUnlockHours);

        assertEquals(1, PlotClaimLimits.limitFor(0, settings));
        assertEquals(1, PlotClaimLimits.limitFor(19 * HOUR_TICKS, settings));
        assertEquals(5, PlotClaimLimits.limitFor(20 * HOUR_TICKS, settings));
        assertEquals(5, PlotClaimLimits.limitFor(100 * HOUR_TICKS, settings));
    }

    @Test
    void customLimitsAreRespected() {
        final CreativeConfig.PlotWorld settings = new CreativeConfig.PlotWorld();
        settings.plotLimit = 8;
        settings.newPlayerPlotLimit = 2;
        settings.playtimeUnlockHours = 3;
        assertEquals(2, PlotClaimLimits.limitFor(3 * HOUR_TICKS - 1, settings));
        assertEquals(8, PlotClaimLimits.limitFor(3 * HOUR_TICKS, settings));
    }
}
