package io.mikaple.crythst.creative.core.pattern;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockPatternTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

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

    @Test
    void parsesLegacyNumericIdsAndMetadata() throws Exception {
        final BlockPattern stone = BlockPattern.parse("1", BuiltInRegistries.BLOCK);
        assertEquals(Blocks.STONE.defaultBlockState(), stone.entries().getFirst().state());
        final BlockPattern redWool = BlockPattern.parse("35:14", BuiltInRegistries.BLOCK);
        assertEquals(Blocks.WOOL.red().defaultBlockState(),
                redWool.entries().getFirst().state());
    }

    @Test
    void expandsArceonColorAndTypePatterns() throws Exception {
        assertFalse(BlockPattern.parse("#cc[lime]", BuiltInRegistries.BLOCK)
                .entries().isEmpty());
        assertFalse(BlockPattern.parse("#type[stone]", BuiltInRegistries.BLOCK)
                .entries().isEmpty());
        final BlockMask mask = BlockMask.parse("#cc[lime]", BuiltInRegistries.BLOCK);
        assertTrue(mask.test((x, y, z) -> Blocks.AIR.defaultBlockState(), 0, 0, 0,
                Blocks.WOOL.lime().defaultBlockState()));
    }

    @Test
    void numericIdsWorkInsideWeightedPatterns() throws Exception {
        final BlockPattern pattern = BlockPattern.parse("70%1,30%35:14",
                BuiltInRegistries.BLOCK);
        assertEquals(2, pattern.entries().size());
    }
}
