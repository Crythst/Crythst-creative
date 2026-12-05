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
        assertEquals(defaults.floorY, generator.surfaceHeightAt(0, 0, 0));
        assertEquals(defaults.roadY, generator.surfaceHeightAt(0, defaults.plotSize, 0));
        assertEquals(Blocks.GRASS_BLOCK.defaultBlockState(),
                generator.blockAt(0, 0, 0, defaults.floorY));
        assertEquals(Blocks.SMOOTH_STONE.defaultBlockState(),
                generator.blockAt(0, defaults.plotSize, 0, defaults.roadY));
    }

    @Test
    void generatedChunkHasFloorAndAirAbove() {
        final CreativeConfig.PlotWorld defaults = new CreativeConfig.PlotWorld();
        final PlotWorldGenerator generator = PlotWorldGenerator.fromConfig(defaults,
                WorldGenSettings.EMPTY);
        final FakeContext context = new FakeContext();
        generator.generate(context);
        assertEquals(Blocks.GRASS_BLOCK.defaultBlockState(),
                context.blocks.get(key(0, defaults.floorY, 0)));
        assertEquals(Blocks.AIR.defaultBlockState(),
                context.blocks.get(key(0, defaults.floorY + 1, 0)));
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
