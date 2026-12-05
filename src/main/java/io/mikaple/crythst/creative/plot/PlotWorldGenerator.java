package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.worldgen.WorldGenContext;
import io.mikaple.crythst.api.worldgen.WorldGenFactory;
import io.mikaple.crythst.api.worldgen.WorldGenSettings;
import io.mikaple.crythst.api.worldgen.WorldGenTerrainSampler;
import io.mikaple.crythst.api.worldgen.WorldGenerator;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * Plot grid generator registered as {@code crythst_creative:plots} and used by
 * a dimension that references {@code crythst:simple}.
 *
 * <p>Layout: {@code plot_size} square plots separated by {@code road_width}
 * roads. Plot floors are one block above the road. Walls are opt-in via
 * {@code wall_height}.</p>
 */
public final class PlotWorldGenerator implements WorldGenerator, WorldGenTerrainSampler {
    public static final String KEY_PLOT_SIZE = "plot_size";
    public static final String KEY_ROAD_WIDTH = "road_width";
    public static final String KEY_FLOOR_Y = "floor_y";
    public static final String KEY_ROAD_Y = "road_y";
    public static final String KEY_WALL_HEIGHT = "wall_height";
    public static final String KEY_BASE_BLOCK = "base_block";
    public static final String KEY_FILLER_BLOCK = "filler_block";
    public static final String KEY_FLOOR_BLOCK = "floor_block";
    public static final String KEY_ROAD_BLOCK = "road_block";
    public static final String KEY_WALL_BLOCK = "wall_block";

    public static final WorldGenFactory FACTORY = (id, settings, biomeSource, seed) ->
            fromSettings(settings);

    private final int plotSize;
    private final int roadWidth;
    private final int floorY;
    private final int roadY;
    private final int wallHeight;
    private final BlockState baseBlock;
    private final BlockState fillerBlock;
    private final BlockState floorBlock;
    private final BlockState roadBlock;
    private final BlockState wallBlock;

    private PlotWorldGenerator(Settings settings) {
        this.plotSize = settings.plotSize;
        this.roadWidth = settings.roadWidth;
        this.floorY = settings.floorY;
        this.roadY = settings.roadY;
        this.wallHeight = settings.wallHeight;
        this.baseBlock = settings.baseBlock;
        this.fillerBlock = settings.fillerBlock;
        this.floorBlock = settings.floorBlock;
        this.roadBlock = settings.roadBlock;
        this.wallBlock = settings.wallBlock;
    }

    public static PlotWorldGenerator fromSettings(WorldGenSettings settings) {
        return fromConfig(CreativeConfigs.get().plotWorld, settings);
    }

    /** Builds a generator from explicit defaults; useful for tests and add-ons. */
    public static PlotWorldGenerator fromConfig(CreativeConfig.PlotWorld defaults,
                                                WorldGenSettings settings) {
        Objects.requireNonNull(defaults, "defaults");
        Objects.requireNonNull(settings, "settings");
        final int floor = settings.getInt(KEY_FLOOR_Y, defaults.floorY);
        final Settings resolved = new Settings(
                settings.getInt(KEY_PLOT_SIZE, defaults.plotSize),
                settings.getInt(KEY_ROAD_WIDTH, defaults.roadWidth),
                floor,
                Math.min(settings.getInt(KEY_ROAD_Y, defaults.roadY), floor - 1),
                settings.getInt(KEY_WALL_HEIGHT, defaults.wallHeight),
                block(settings.getString(KEY_BASE_BLOCK, defaults.baseBlock)),
                block(settings.getString(KEY_FILLER_BLOCK, defaults.fillerBlock)),
                block(settings.getString(KEY_FLOOR_BLOCK, defaults.floorBlock)),
                block(settings.getString(KEY_ROAD_BLOCK, defaults.roadBlock)),
                block(settings.getString(KEY_WALL_BLOCK, defaults.wallBlock)));
        return new PlotWorldGenerator(resolved);
    }

    @Override
    public void generate(WorldGenContext context) {
        final int cellSize = plotSize + roadWidth;
        final int minY = context.minY();
        final int maxY = context.maxY();
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                final int worldX = context.minBlockX() + localX;
                final int worldZ = context.minBlockZ() + localZ;
                final int localCellX = Math.floorMod(worldX, cellSize);
                final int localCellZ = Math.floorMod(worldZ, cellSize);
                final boolean road = localCellX >= plotSize || localCellZ >= plotSize;
                final int surfaceY = road ? roadY : floorY;
                final int fillerBottom = Math.max(minY, surfaceY - 3);

                for (int y = minY; y <= maxY; y++) {
                    if (y > surfaceY) {
                        context.setBlock(localX, y, localZ, Blocks.AIR.defaultBlockState());
                    } else if (y == surfaceY) {
                        context.setBlock(localX, y, localZ, road ? roadBlock : floorBlock);
                    } else if (y >= fillerBottom) {
                        context.setBlock(localX, y, localZ, fillerBlock);
                    } else {
                        context.setBlock(localX, y, localZ, baseBlock);
                    }
                }

                if (!road && wallHeight > 0
                        && (localCellX == 0 || localCellX == plotSize - 1
                        || localCellZ == 0 || localCellZ == plotSize - 1)) {
                    for (int i = 1; i <= wallHeight; i++) {
                        context.setBlock(localX, floorY + i, localZ, wallBlock);
                    }
                }
            }
        }
    }

    @Override
    public int surfaceHeightAt(long seed, int blockX, int blockZ) {
        final int cellSize = plotSize + roadWidth;
        final int localX = Math.floorMod(blockX, cellSize);
        final int localZ = Math.floorMod(blockZ, cellSize);
        return (localX >= plotSize || localZ >= plotSize) ? roadY : floorY;
    }

    @Override
    public BlockState blockAt(long seed, int blockX, int blockZ, int blockY) {
        final int cellSize = plotSize + roadWidth;
        final int localX = Math.floorMod(blockX, cellSize);
        final int localZ = Math.floorMod(blockZ, cellSize);
        final boolean road = localX >= plotSize || localZ >= plotSize;
        final int surfaceY = road ? roadY : floorY;
        if (blockY > surfaceY) {
            return Blocks.AIR.defaultBlockState();
        }
        if (blockY == surfaceY) {
            return road ? roadBlock : floorBlock;
        }
        return blockY >= surfaceY - 3 ? fillerBlock : baseBlock;
    }

    private static BlockState block(String id) {
        final Identifier location = Identifier.tryParse(id);
        if (location == null) {
            throw new IllegalArgumentException("Invalid block id: " + id);
        }
        return BuiltInRegistries.BLOCK.getOptional(location)
                .map(Block::defaultBlockState)
                .orElseThrow(() -> new IllegalArgumentException("Unknown block id: " + id));
    }

    private record Settings(int plotSize, int roadWidth, int floorY, int roadY,
                            int wallHeight, BlockState baseBlock, BlockState fillerBlock,
                            BlockState floorBlock, BlockState roadBlock, BlockState wallBlock) {
        private Settings {
            if (plotSize < 16) {
                throw new IllegalArgumentException("plot_size must be at least 16: " + plotSize);
            }
            if (roadWidth < 0) {
                throw new IllegalArgumentException("road_width must not be negative: " + roadWidth);
            }
            if (floorY <= roadY) {
                throw new IllegalArgumentException("floor_y must be above road_y");
            }
            if (wallHeight < 0) {
                throw new IllegalArgumentException("wall_height must not be negative");
            }
        }
    }
}
