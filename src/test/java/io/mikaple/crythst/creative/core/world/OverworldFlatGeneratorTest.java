package io.mikaple.crythst.creative.core.world;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void overworldFlatGeneratorDisablesAllStructureSets() {
        final HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        final ChunkGenerator generator = OverworldFlatGenerator.createGenerator(registries);
        final FlatLevelGeneratorSettings settings =
                assertInstanceOf(FlatLevelSource.class, generator).settings();
        assertTrue(settings.structureOverrides().isPresent(),
                "an empty Optional would enable every structure set");
        assertEquals(0, settings.structureOverrides().get().size());
        assertEquals(4, settings.getLayers().size());
    }
}
