package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.worldgen.WorldGenContext;
import io.mikaple.crythst.api.worldgen.WorldGenSettings;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotWorldGeneratorTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void plotAndRoadHeightsDiffer() {
        final CreativeConfig.PlotWorld defaults = new CreativeConfig.PlotWorld();
        final PlotWorldGenerator generator = PlotWorldGenerator.fromConfig(defaults,
                WorldGenSettings.EMPTY);
        final int plotX = defaults.roadWidth / 2 + 1;
        assertEquals(defaults.plotHeight, generator.surfaceHeightAt(0, plotX, plotX));
        assertEquals(defaults.roadHeight, generator.surfaceHeightAt(0, 0, 0));
        assertEquals(Blocks.GRASS_BLOCK.defaultBlockState(),
                generator.blockAt(0, plotX, plotX, defaults.plotHeight));
        assertEquals(Blocks.IRON_BLOCK.defaultBlockState(),
                generator.blockAt(0, 0, 0, defaults.roadHeight));
    }

    @Test
    void classifiesPlotWallAndRoadColumns() {
        final CreativeConfig.PlotWorld defaults = new CreativeConfig.PlotWorld();
        final int eastWall = defaults.roadOffsetX + PlotWorld.pathLower(defaults)
                + defaults.plotSize + 1;
        assertEquals(PlotWorld.Kind.WALL, PlotWorld.kindAtWorld(eastWall,
                defaults.roadOffsetZ + PlotWorld.pathLower(defaults) + 5, defaults));
        assertEquals(PlotWorld.Kind.ROAD, PlotWorld.kindAtWorld(
                defaults.roadOffsetX, defaults.roadOffsetZ, defaults));
        assertTrue(PlotWorld.isInfrastructure(eastWall,
                defaults.roadOffsetZ + PlotWorld.pathLower(defaults) + 5, defaults));
        assertFalse(PlotWorld.isInfrastructure(
                defaults.roadOffsetX + PlotWorld.pathLower(defaults) + 5,
                defaults.roadOffsetZ + PlotWorld.pathLower(defaults) + 5, defaults));
    }

    @Test
    void generatedChunkHasFloorAndAirAbove() {
        final CreativeConfig.PlotWorld defaults = new CreativeConfig.PlotWorld();
        final PlotWorldGenerator generator = PlotWorldGenerator.fromConfig(defaults,
                WorldGenSettings.EMPTY);
        final FakeContext context = new FakeContext();
        generator.generate(context);
        final int plotX = defaults.roadWidth / 2 + 1;
        assertEquals(Blocks.GRASS_BLOCK.defaultBlockState(),
                context.blocks.get(key(plotX, defaults.plotHeight, plotX)));
        org.junit.jupiter.api.Assertions.assertNull(
                context.blocks.get(key(plotX, defaults.plotHeight + 1, plotX)));
    }

    private static long key(int x, int y, int z) {
        return ((long) x & 0xFFFFFL) | (((long) y & 0xFFFFFL) << 20)
                | (((long) z & 0xFFFFFL) << 40);
    }

    private static final class FakeContext implements WorldGenContext {
        private final Map<Long, BlockState> blocks = new HashMap<>();

        @Override
        public long seed() {
            return 1L;
        }

        @Override
        public ChunkPos chunkPos() {
            return new ChunkPos(0, 0);
        }

        @Override
        public int minY() {
            return -64;
        }

        @Override
        public int maxY() {
            return 319;
        }

        @Override
        public int seaLevel() {
            return 63;
        }

        @Override
        public RandomSource random() {
            return RandomSource.create(1L);
        }

        @Override
        public int heightAt(int localX, int localZ) {
            return 64;
        }

        @Override
        public void setBlock(int localX, int y, int localZ, BlockState state) {
            blocks.put(key(localX, y, localZ), state);
        }

        @Override
        public void setBiome(int localX, int y, int localZ, Holder<Biome> biome) {
        }

        @Override
        public void setBlockEntity(int localX, int y, int localZ, CompoundTag tag) {
        }
    }
}
