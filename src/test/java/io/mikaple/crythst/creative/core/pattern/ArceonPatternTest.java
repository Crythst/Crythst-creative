package io.mikaple.crythst.creative.core.pattern;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArceonPatternTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void blendMergesPatterns() throws Exception {
        final BlockPattern pattern = BlockPattern.parse("#blend[minecraft:stone,minecraft:dirt]",
                BuiltInRegistries.BLOCK);
        assertEquals(2, pattern.entries().size());
        assertTrue(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.STONE)));
        assertTrue(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.DIRT)));
    }

    @Test
    void colorSupportsMultipleValues() throws Exception {
        final BlockPattern pattern = BlockPattern.parse("#cc[red,blue]",
                BuiltInRegistries.BLOCK);
        assertTrue(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.WOOL.red())));
        assertTrue(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.WOOL.blue())));
        assertFalse(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.WOOL.lime())));
    }

    @Test
    void typeMatchesWholePathSegments() throws Exception {
        final BlockPattern pattern = BlockPattern.parse("#type[wool]",
                BuiltInRegistries.BLOCK);
        assertTrue(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.WOOL.red())));
        assertFalse(pattern.entries().stream()
                .anyMatch(entry -> entry.state().is(Blocks.REDSTONE_LAMP)));
    }
}
