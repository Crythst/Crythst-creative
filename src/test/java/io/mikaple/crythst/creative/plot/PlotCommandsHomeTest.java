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
    }

    @Test
    void ignoresOtherPlotCommandsAndVanillaNamespace() {
        assertFalse(PlotCommands.isHomeCommand("/p"));
        assertFalse(PlotCommands.isHomeCommand("/p info"));
        assertFalse(PlotCommands.isHomeCommand("/plot auto"));
        assertFalse(PlotCommands.isHomeCommand("/p home extra"));
        assertFalse(PlotCommands.isHomeCommand("/minecraft:p home"));
        assertFalse(PlotCommands.isHomeCommand(""));
        assertFalse(PlotCommands.isHomeCommand(null));
    }
}
