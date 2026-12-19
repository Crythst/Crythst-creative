package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotProtectionRegionTest {
    @Test
    void plotWorldRegionMustBeFullyCoveredByBuildablePlots() {
        final Plot first = new Plot(1L, PlotWorld.DIMENSION,
                RegionBounds.xzOnly(0, 0, 15, 15), UUID.randomUUID(), "owner");
        final Plot second = new Plot(2L, PlotWorld.DIMENSION,
                RegionBounds.xzOnly(16, 0, 31, 15), UUID.randomUUID(), "other");
        assertTrue(PlotProtection.coversRegion(true, List.of(first, second),
                plot -> plot.id() == 1L, 1, 1, 14, 14));
        assertFalse(PlotProtection.coversRegion(true, List.of(first, second),
                plot -> plot.id() == 1L, 1, 1, 16, 14),
                "crossing into another player's plot must be denied");
        assertFalse(PlotProtection.coversRegion(true, List.of(first, second),
                plot -> plot.id() == 1L, -1, 1, 14, 14),
                "unclaimed plot-world roads must be denied");
        assertTrue(PlotProtection.coversRegion(true, List.of(first, second),
                plot -> true, 0, 0, 31, 15),
                "adjacent buildable plots cover the whole box");
    }

    @Test
    void nonPlotWorldOnlyRejectsClaimedPlotsThePlayerCannotBuildOn() {
        final Plot claim = new Plot(3L, PlotWorld.DIMENSION,
                RegionBounds.xzOnly(0, 0, 15, 15), UUID.randomUUID(), "owner");
        assertTrue(PlotProtection.coversRegion(false, List.of(claim),
                plot -> plot.id() == 3L, 100, 100, 120, 120),
                "unclaimed overworld terrain is unrestricted");
        assertFalse(PlotProtection.coversRegion(false, List.of(claim),
                plot -> false, 10, 10, 20, 20),
                "a claimed plot still denies non-members in other worlds");
    }

    @Test
    void disabledWorldEditPlotFlagDeniesRegion() {
        final Plot plot = new Plot(4L, PlotWorld.DIMENSION,
                RegionBounds.xzOnly(0, 0, 15, 15), UUID.randomUUID(), "owner");
        plot.setFlag("world.worldedit.allow", "false");
        assertFalse(PlotProtection.coversRegion(true, List.of(plot),
                p -> p.booleanFlag("world.worldedit.allow")
                        && p.canBuild(UUID.randomUUID(), "owner"),
                1, 1, 14, 14));
    }
}
