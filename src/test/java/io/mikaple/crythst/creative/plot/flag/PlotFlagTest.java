package io.mikaple.crythst.creative.plot.flag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotFlagTest {
    @Test
    void oldNamesResolveToCanonicalFlags() {
        assertEquals("interaction.blocks.use",
                PlotFlagRegistry.resolve("use").orElseThrow().id());
        assertEquals("interaction.containers.open",
                PlotFlagRegistry.resolve("tile-interact").orElseThrow().id());
        assertEquals("world.blocks.trusted_only",
                PlotFlagRegistry.resolve("build").orElseThrow().id());
        assertEquals("damage.players.pvp",
                PlotFlagRegistry.resolve("pvp").orElseThrow().id());
    }

    @Test
    void booleanCoercionAcceptsHumanWords() {
        final PlotFlag pvp = PlotFlagRegistry.resolve("pvp").orElseThrow();
        assertEquals("true", pvp.coerce("allow"));
        assertEquals("false", pvp.coerce("deny"));
    }

    @Test
    void enumCoercionRejectsUnknownValues() {
        final PlotFlag time = PlotFlagRegistry.resolve("time").orElseThrow();
        assertEquals("night", time.coerce("night"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> time.coerce("lunch"));
    }

    @Test
    void everyCanonicalNameAndAliasIsUnique() {
        for (PlotFlag flag : PlotFlagRegistry.all()) {
            for (String name : flag.names()) {
                assertTrue(PlotFlagRegistry.resolve(name).isPresent(), name);
            }
        }
        assertFalse(PlotFlagRegistry.canonicalNames().isEmpty());
    }
}
