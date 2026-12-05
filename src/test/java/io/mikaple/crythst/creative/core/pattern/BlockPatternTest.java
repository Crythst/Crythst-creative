package io.mikaple.crythst.creative.core.pattern;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockPatternTest {
    @Test
    void splitsOnlyTopLevelCommas() {
        final List<String> parts = BlockPattern.splitTopLevel(
                "70%minecraft:oak_stairs[facing=north,half=top],30%minecraft:stone");
        assertEquals(2, parts.size());
        assertEquals("70%minecraft:oak_stairs[facing=north,half=top]", parts.get(0));
        assertEquals("30%minecraft:stone", parts.get(1));
    }

    @Test
    void keepsQuotedCommas() {
        final List<String> parts = BlockPattern.splitTopLevel("stone,\"a,b\",dirt");
        assertEquals(3, parts.size());
        assertEquals("\"a,b\"", parts.get(1));
    }

    @Test
    void handlesSingleToken() {
        assertEquals(List.of("stone"), BlockPattern.splitTopLevel("stone"));
    }
}
