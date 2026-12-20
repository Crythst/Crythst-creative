package io.mikaple.crythst.creative.essential;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeleportCommandsTest {
    @Test
    void parsesAbsoluteAndRelativeCoordinates() {
        assertEquals(12.5, TeleportCommands.parseCoordinate("12.5", 100.0));
        assertEquals(-3.0, TeleportCommands.parseCoordinate("-3", 100.0));
        assertEquals(100.0, TeleportCommands.parseCoordinate("~", 100.0));
        assertEquals(107.25, TeleportCommands.parseCoordinate("~7.25", 100.0));
        assertEquals(92.0, TeleportCommands.parseCoordinate("~-8", 100.0));
        assertNull(TeleportCommands.parseCoordinate("player", 100.0));
        assertNull(TeleportCommands.parseCoordinate("~abc", 100.0));
        assertNull(TeleportCommands.parseCoordinate("NaN", 100.0));
        assertNull(TeleportCommands.parseCoordinate("", 100.0));
    }

    @Test
    void resolvesWorldAliasesAndDimensionIds() {
        assertEquals("minecraft:overworld",
                TeleportCommands.dimensionKey("overworld").orElseThrow().identifier().toString());
        assertEquals("minecraft:overworld",
                TeleportCommands.dimensionKey("world").orElseThrow().identifier().toString());
        assertEquals("minecraft:the_nether",
                TeleportCommands.dimensionKey("nether").orElseThrow().identifier().toString());
        assertEquals("minecraft:the_end",
                TeleportCommands.dimensionKey("end").orElseThrow().identifier().toString());
        assertEquals("crythst_creative:plot",
                TeleportCommands.dimensionKey("plot").orElseThrow().identifier().toString());
        assertEquals("crythst_creative:plot",
                TeleportCommands.dimensionKey("crythst_creative:plot")
                        .orElseThrow().identifier().toString());
        assertEquals("custom:world",
                TeleportCommands.dimensionKey("custom:world").orElseThrow().identifier().toString());
        assertTrue(TeleportCommands.dimensionKey(" ").isEmpty());
        assertTrue(TeleportCommands.dimensionKey("bad id").isEmpty());
        assertTrue(TeleportCommands.dimensionKey(null).isEmpty());
    }
}
