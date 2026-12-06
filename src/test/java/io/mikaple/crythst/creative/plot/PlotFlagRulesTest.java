package io.mikaple.crythst.creative.plot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PlotFlagRulesTest {
    @Test
    void timedFlagDefaultsToDisabled() {
        assertArrayEquals(new int[]{0, 0}, PlotFlagRules.parseTimed(null));
        assertArrayEquals(new int[]{0, 0}, PlotFlagRules.parseTimed(""));
        assertArrayEquals(new int[]{0, 0}, PlotFlagRules.parseTimed("0 0"));
    }

    @Test
    void timedFlagReadsSecondsAndAmount() {
        assertArrayEquals(new int[]{30, 4}, PlotFlagRules.parseTimed("30 4"));
        assertArrayEquals(new int[]{30, 1}, PlotFlagRules.parseTimed("30"));
        assertArrayEquals(new int[]{5, 2}, PlotFlagRules.parseTimed("  5   2 "));
    }

    @Test
    void invalidTimedValuesFallBackToDisabledInterval() {
        assertArrayEquals(new int[]{0, 1}, PlotFlagRules.parseTimed("bad"));
        assertArrayEquals(new int[]{0, 1}, PlotFlagRules.parseTimed("bad bad"));
    }
}
