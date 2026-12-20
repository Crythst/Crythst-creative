package io.mikaple.crythst.creative.plot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotCommandsHomeTest {
    @Test
    void recognisesHomeFormsForPlotRootAliases() {
        assertTrue(PlotCommands.isHomeCommand("/p home"));
        assertTrue(PlotCommands.isHomeCommand("p h"));
        assertTrue(PlotCommands.isHomeCommand("/plot home"));
        assertTrue(PlotCommands.isHomeCommand("/plot h"));
        assertTrue(PlotCommands.isHomeCommand("/plots home"));
        assertTrue(PlotCommands.isHomeCommand("/ps h"));
        assertTrue(PlotCommands.isHomeCommand("  //P   HOME  "));
        assertTrue(PlotCommands.isHomeCommand("/p home 1"));
        assertTrue(PlotCommands.isHomeCommand("/plot home 2"));
        assertTrue(PlotCommands.isHomeCommand("/p h 25"));
    }

    @Test
    void numberedHomeRequiresPositiveIndex() {
        assertTrue(PlotCommands.isHomeCommand("/p home 1"));
        assertFalse(PlotCommands.isHomeCommand("/p home 0"));
        assertFalse(PlotCommands.isHomeCommand("/p home -3"));
        assertFalse(PlotCommands.isHomeCommand("/p home abc"));
    }

    @Test
    void ignoresOtherPlotCommandsAndVanillaNamespace() {
        assertFalse(PlotCommands.isHomeCommand("/p"));
        assertFalse(PlotCommands.isHomeCommand("/p info"));
        assertFalse(PlotCommands.isHomeCommand("/plot auto"));
        assertFalse(PlotCommands.isHomeCommand("/p home extra"));
        assertFalse(PlotCommands.isHomeCommand("/p home 0"));
        assertFalse(PlotCommands.isHomeCommand("/p home -1"));
        assertFalse(PlotCommands.isHomeCommand("/p home 1 extra"));
        assertFalse(PlotCommands.isHomeCommand("/minecraft:p home"));
        assertFalse(PlotCommands.isHomeCommand(""));
        assertFalse(PlotCommands.isHomeCommand(null));
    }
}
