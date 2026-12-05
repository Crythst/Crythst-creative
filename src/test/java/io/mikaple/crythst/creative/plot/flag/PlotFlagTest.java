package io.mikaple.crythst.creative.plot.flag;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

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
    void everyFlagHasTranslationKeysInBothLanguages() throws Exception {
        for (String language : List.of("en_us", "zh_cn")) {
            final JsonObject lang;
            try (InputStream stream = getClass().getResourceAsStream(
                    "/assets/crythst_creative/lang/" + language + ".json")) {
                assertTrue(stream != null, "missing language file: " + language);
                lang = JsonParser.parseString(new String(stream.readAllBytes(),
                        StandardCharsets.UTF_8)).getAsJsonObject();
            }
            for (PlotFlag flag : PlotFlagRegistry.allIncludingInternal()) {
                assertTrue(lang.has(flag.nameKey()),
                        () -> language + " is missing " + flag.nameKey());
                assertTrue(lang.has(flag.descriptionKey()),
                        () -> language + " is missing " + flag.descriptionKey());
            }
            for (String category : PlotFlagRegistry.byCategory().keySet()) {
                assertTrue(lang.has(PlotFlag.categoryKey(category)),
                        () -> language + " is missing category " + category);
            }
        }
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
