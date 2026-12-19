package io.mikaple.crythst.creative.core.world;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverworldFlatGeneratorTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void defaultLayersAreThreeWhiteConcreteThenOneWhiteGlass() {
        final List<FlatLayerInfo> layers = OverworldFlatGenerator.defaultLayers();
        assertEquals(2, layers.size());
        assertEquals(3, layers.get(0).getHeight());
        assertEquals(Blocks.CONCRETE.white().defaultBlockState(),
                layers.get(0).getBlockState());
        assertEquals(1, layers.get(1).getHeight());
        assertEquals(Blocks.STAINED_GLASS.white().defaultBlockState(),
                layers.get(1).getBlockState());
    }
}
