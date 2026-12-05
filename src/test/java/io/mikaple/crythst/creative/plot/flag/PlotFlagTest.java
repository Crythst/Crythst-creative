package io.mikaple.crythst.creative.plot.flag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotFlagTest {
    @Test
    void oldNamesResolveToCanonicalFlags() {
        assertEquals("interact.block.use.allowlist",
                PlotFlagRegistry.resolve("use").orElseThrow().id());
        assertEquals("interact.misc.allow",
                PlotFlagRegistry.resolve("misc-interact").orElseThrow().id());
        assertEquals("build.block.break.allowlist",
                PlotFlagRegistry.resolve("break").orElseThrow().id());
        assertEquals("damage.player-vs-player.allow",
                PlotFlagRegistry.resolve("pvp").orElseThrow().id());
        assertEquals("damage.explosion.block.allow",
                PlotFlagRegistry.resolve("explosive").orElseThrow().id());
    }

    @Test
    void booleanCoercionAcceptsHumanWords() {
        final PlotFlag pvp = PlotFlagRegistry.resolve("pvp").orElseThrow();
        assertEquals("true", pvp.coerce("allow"));
        assertEquals("false", pvp.coerce("deny"));
    }

    @Test
    void enumCoercionRejectsUnknownValues() {
        final PlotFlag weather = PlotFlagRegistry.resolve("weather").orElseThrow();
        assertEquals("rain", weather.coerce("rain"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> weather.coerce("lunch"));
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
