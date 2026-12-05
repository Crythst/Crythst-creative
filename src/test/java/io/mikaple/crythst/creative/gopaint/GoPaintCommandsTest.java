package io.mikaple.crythst.creative.gopaint;

import io.mikaple.crythst.creative.brush.BrushRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoPaintCommandsTest {
    @Test
    void presetAliasesResolveToSharedBrushes() {
        GoPaintCommands.registerPresetAliases();

        assertEquals("boulder",
                BrushRegistry.find("gopaint:surface-rock").orElseThrow().id());
        assertEquals("erode",
                BrushRegistry.find("gp:surface-smooth").orElseThrow().id());
        assertEquals("melt",
                BrushRegistry.find("gopaint:surface-melt").orElseThrow().id());
    }

    @Test
    void surfaceVariantsAreExposed() {
        assertTrue(GoPaintCommands.surfaceVariants().containsKey("rock"));
        assertTrue(GoPaintCommands.surfaceVariants().containsKey("smooth"));
        assertTrue(GoPaintCommands.surfaceVariants().containsKey("melt"));
    }
}
