package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.worldgen.WorldGenContext;
import io.mikaple.crythst.api.worldgen.WorldGenFactory;
import io.mikaple.crythst.api.worldgen.WorldGenSettings;
import io.mikaple.crythst.api.worldgen.WorldGenTerrainSampler;
import io.mikaple.crythst.api.worldgen.WorldGenerator;
import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * PlotSquared Classic-compatible grid generator.
 *
 * <p>Layout per cell ({@code plotSize + roadWidth + 2}): road strip, wall stripe,
 * plot interior, wall stripe, road strip. Defaults match PlotSquared 7.x:
 * plot.size 42, road.width 7, plot.height 62, road.height 62, wall.height 62,
 * bedrock enabled, stone plot filling, grass plot floor, quartz road and stone
 * slab wall top.</p>
 */
public final class PlotWorldGenerator implements WorldGenerator, WorldGenTerrainSampler {
    public static final String KEY_PLOT_SIZE = "plot_size";
    public static final String KEY_ROAD_WIDTH = "road_width";
    public static final String KEY_ROAD_OFFSET_X = "road_offset_x";
    public static final String KEY_ROAD_OFFSET_Z = "road_offset_z";
    public static final String KEY_PLOT_HEIGHT = "plot_height";
    public static final String KEY_ROAD_HEIGHT = "road_height";
    public static final String KEY_WALL_HEIGHT = "wall_height";
    public static final String KEY_PLOT_BEDROCK = "plot_bedrock";
    public static final String KEY_PLACE_TOP_BLOCK = "place_top_block";
    public static final String KEY_PLOT_FILLING = "plot_filling_block";
    public static final String KEY_PLOT_FLOOR = "plot_floor_block";
    public static final String KEY_WALL_FILLING = "wall_filling_block";
    public static final String KEY_WALL_BLOCK = "wall_block";
    public static final String KEY_CLAIMED_WALL_BLOCK = "claimed_wall_block";
    public static final String KEY_ROAD_BLOCK = "road_block";
    public static final String KEY_BIOME = "biome";
    public static final String KEY_PLOT_SCHEMATIC = "plot_schematic";
    public static final String KEY_ROAD_SCHEMATIC = "road_schematic";
    public static final String KEY_ROAD_EDGE_BLOCK = "road_edge_block";

    public static final WorldGenFactory FACTORY = (id, settings, biomeSource, seed) ->
            fromSettings(settings);

    private final int plotSize;
    private final int roadWidth;
    private final int roadOffsetX;
    private final int roadOffsetZ;
    private final int plotHeight;
    private final int roadHeight;
    private final int wallHeight;
    private final boolean plotBedrock;
    private final boolean placeTopBlock;
    private final BlockState plotFilling;
    private final BlockState plotFloor;
    private final BlockState wallFilling;
    private final BlockState wallTop;
    private final BlockState claimedWall;
    private final BlockState road;
    private final BlockState roadEdge;
    private final PlotSchematic plotBlueprint;
    private final PlotSchematic roadBlueprint;

    private PlotWorldGenerator(Settings settings) {
        this.plotSize = settings.plotSize;
        this.roadWidth = settings.roadWidth;
        this.roadOffsetX = settings.roadOffsetX;
        this.roadOffsetZ = settings.roadOffsetZ;
        this.plotHeight = settings.plotHeight;
        this.roadHeight = settings.roadHeight;
        this.wallHeight = settings.wallHeight;
        this.plotBedrock = settings.plotBedrock;
        this.placeTopBlock = settings.placeTopBlock;
        this.plotFilling = settings.plotFilling;
        this.plotFloor = settings.plotFloor;
        this.wallFilling = settings.wallFilling;
        this.wallTop = settings.wallTop;
        this.claimedWall = settings.claimedWall;
        this.road = settings.road;
        this.roadEdge = settings.roadEdge;
        this.plotBlueprint = loadSchematic(settings.plotSchematic);
        this.roadBlueprint = loadSchematic(settings.roadSchematic);
    }

    public static PlotWorldGenerator fromSettings(WorldGenSettings settings) {
        return fromConfig(CreativeConfigs.get().plotWorld, settings);
    }

    /** Builds a generator from explicit defaults; useful for tests and add-ons. */
    public static PlotWorldGenerator fromConfig(CreativeConfig.PlotWorld defaults,
                                                WorldGenSettings settings) {
        Objects.requireNonNull(defaults, "defaults");
        Objects.requireNonNull(settings, "settings");
        final Settings resolved = new Settings(
                settings.getInt(KEY_PLOT_SIZE, defaults.plotSize),
                settings.getInt(KEY_ROAD_WIDTH, defaults.roadWidth),
                settings.getInt(KEY_ROAD_OFFSET_X, defaults.roadOffsetX),
                settings.getInt(KEY_ROAD_OFFSET_Z, defaults.roadOffsetZ),
                settings.getInt(KEY_PLOT_HEIGHT, defaults.plotHeight),
                settings.getInt(KEY_ROAD_HEIGHT, defaults.roadHeight),
                settings.getInt(KEY_WALL_HEIGHT, defaults.wallHeight),
                settings.getBoolean(KEY_PLOT_BEDROCK, defaults.plotBedrock),
                settings.getBoolean(KEY_PLACE_TOP_BLOCK, defaults.placeTopBlock),
                block(settings.getString(KEY_PLOT_FILLING, defaults.plotFillingBlock)),
                block(settings.getString(KEY_PLOT_FLOOR, defaults.plotFloorBlock)),
                block(settings.getString(KEY_WALL_FILLING, defaults.wallFillingBlock)),
                block(settings.getString(KEY_WALL_BLOCK, defaults.wallBlock)),
                block(settings.getString(KEY_CLAIMED_WALL_BLOCK, defaults.claimedWallBlock)),
                block(settings.getString(KEY_ROAD_BLOCK, defaults.roadBlock)),
                block(settings.getString(KEY_ROAD_EDGE_BLOCK, defaults.roadEdgeBlock)),
                settings.getString(KEY_PLOT_SCHEMATIC, defaults.plotSchematic),
                settings.getString(KEY_ROAD_SCHEMATIC, defaults.roadSchematic));
        return new PlotWorldGenerator(resolved);
    }

    @Override
    public void generate(WorldGenContext context) {
        final int cellSize = cellSize();
        final int minY = context.minY();
        final int maxY = context.maxY();
        final int startY = plotBedrock ? minY + 1 : minY;
        // Use a local layout view with the resolved generator values.
        final int lower = lower();
        final int upper = upper();

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                final int worldX = context.minBlockX() + localX;
                final int worldZ = context.minBlockZ() + localZ;
                final int cellX = Math.floorMod(worldX - roadOffsetX, cellSize);
                final int cellZ = Math.floorMod(worldZ - roadOffsetZ, cellSize);
                final boolean roadCell = roadWidth != 0 && (cellX < lower || cellX > upper
                        || cellZ < lower || cellZ > upper);
                final boolean wallCell = roadWidth != 0 && !roadCell
                        && (cellX == lower || cellX == upper || cellZ == lower || cellZ == upper);

                if (plotBedrock && minY >= context.minY() && minY <= context.maxY()) {
                    context.setBlock(localX, minY, localZ, Blocks.BEDROCK.defaultBlockState());
                }

                final int top = roadCell ? roadHeight : wallCell ? wallHeight
                        : plotHeight;
                final int fillTop = roadCell ? roadHeight
                        : wallCell ? wallHeight : plotHeight - 1;
                final BlockState fill = roadCell
                        ? roadState(cellX, cellZ)
                        : wallCell ? wallFilling : plotFilling;
                for (int y = Math.max(startY, minY); y <= Math.min(fillTop, maxY); y++) {
                    context.setBlock(localX, y, localZ, fill);
                }
                if (wallCell && placeTopBlock && wallHeight + 1 <= maxY) {
                    context.setBlock(localX, wallHeight + 1, localZ, wallTop);
                } else if (!roadCell && !wallCell && plotHeight <= maxY) {
                    context.setBlock(localX, plotHeight, localZ, plotFloor);
                }
                if (!roadCell && !wallCell && plotBlueprint != null) {
                    applySchematic(context, localX, localZ, cellX, cellZ, plotSize,
                            plotHeight + 1, plotBlueprint);
                } else if (roadCell && roadBlueprint != null) {
                    applySchematic(context, localX, localZ, cellX, cellZ, cellSize,
                            roadHeight + 1, roadBlueprint);
                }
            }
        }
    }

    private void applySchematic(WorldGenContext context, int localX, int localZ,
                                int localCellX, int localCellZ, int regionSize, int baseY,
                                PlotSchematic blueprint) {
        final int offsetX = (regionSize - blueprint.sizeX()) / 2;
        final int offsetZ = (regionSize - blueprint.sizeZ()) / 2;
        final int schematicX = localCellX - offsetX;
        final int schematicZ = localCellZ - offsetZ;
        if (schematicX < 0 || schematicZ < 0
                || schematicX >= blueprint.sizeX()
                || schematicZ >= blueprint.sizeZ()) {
            return;
        }
        for (int y = 0; y < blueprint.sizeY(); y++) {
            final BlockState state = blueprint.stateAt(
                    blueprint.minX() + schematicX,
                    blueprint.minY() + y,
                    blueprint.minZ() + schematicZ);
            if (state != null && !state.isAir()) {
                final int worldY = baseY + y;
                if (worldY >= context.minY() && worldY <= context.maxY()) {
                    context.setBlock(localX, worldY, localZ, state);
                    final var blockEntity = blueprint.blockEntityAt(
                            blueprint.minX() + schematicX,
                            blueprint.minY() + y,
                            blueprint.minZ() + schematicZ);
                    if (blockEntity != null) {
                        try {
                            context.setBlockEntity(localX, worldY, localZ, blockEntity);
                        } catch (UnsupportedOperationException ignored) {
                        }
                    }
                }
            }
        }
    }

    private static PlotSchematic loadSchematic(String configured) {
        if (configured == null || configured.isBlank()) {
            return null;
        }
        if (!io.mikaple.crythst.creative.core.compat.QuasarSupport.available()) {
            CrythstCreative.LOGGER.warn(
                    "Plot generation schematic {} configured but Crythst-quasar is not installed; ignoring",
                    configured);
            return null;
        }
        try {
            Path path = Path.of(configured);
            if (!path.isAbsolute()) {
                path = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                        .resolve("crythst").resolve("creative").resolve("schematics")
                        .resolve(configured);
            }
            if (!Files.isRegularFile(path)) {
                CrythstCreative.LOGGER.warn("Plot generation schematic not found: {}", path);
                return null;
            }
            return QuasarPlotSchematic.read(path);
        } catch (Exception error) {
            CrythstCreative.LOGGER.warn("Could not read plot generation schematic {}", configured,
                    error);
            return null;
        }
    }

    @Override
    public int surfaceHeightAt(long seed, int blockX, int blockZ) {
        final int cellSize = cellSize();
        final int lower = lower();
        final int upper = upper();
        final int x = Math.floorMod(blockX - roadOffsetX, cellSize);
        final int z = Math.floorMod(blockZ - roadOffsetZ, cellSize);
        final boolean road = roadWidth != 0 && (x < lower || x > upper || z < lower || z > upper);
        final boolean wall = roadWidth != 0 && !road
                && (x == lower || x == upper || z == lower || z == upper);
        return plotHeight;
    }

    @Override
    public BlockState blockAt(long seed, int blockX, int blockZ, int blockY) {
        final int cellSize = cellSize();
        final int lower = lower();
        final int upper = upper();
        final int x = Math.floorMod(blockX - roadOffsetX, cellSize);
        final int z = Math.floorMod(blockZ - roadOffsetZ, cellSize);
        final boolean road = roadWidth != 0 && (x < lower || x > upper || z < lower || z > upper);
        final boolean wall = roadWidth != 0 && !road
                && (x == lower || x == upper || z == lower || z == upper);
        if (road) {
            return blockY <= roadHeight
                    ? roadState(x, z)
                    : Blocks.AIR.defaultBlockState();
        }
        if (wall) {
            if (blockY <= wallHeight) {
                return wallFilling;
            }
            if (placeTopBlock && blockY == wallHeight + 1) {
                return wallTop;
            }
            return Blocks.AIR.defaultBlockState();
        }
        if (blockY < plotHeight) {
            return plotFilling;
        }
        return blockY == plotHeight ? plotFloor : Blocks.AIR.defaultBlockState();
    }

    private int cellSize() {
        return plotSize + (roadWidth == 0 ? 0 : roadWidth + 2);
    }

    private int lower() {
        return roadWidth == 0 ? -1 : (roadWidth + 2) / 2;
    }

    private int upper() {
        return roadWidth == 0 ? plotSize + 1 : lower() + plotSize + 1;
    }

    private BlockState roadState(int localX, int localZ) {
        if (roadWidth <= 0) {
            return road;
        }
        final int lower = lower();
        final int upper = upper();
        final boolean roadX = localX < lower || localX > upper;
        final boolean roadZ = localZ < lower || localZ > upper;
        if (!roadX && !roadZ) {
            return road;
        }
        final int indexX = roadX ? roadIndex(localX, lower, upper) : -1;
        final int indexZ = roadZ ? roadIndex(localZ, lower, upper) : -1;
        final boolean edge = (roadX && (indexX == 0 || indexX == roadWidth - 1))
                || (roadZ && (indexZ == 0 || indexZ == roadWidth - 1));
        return edge ? roadEdge : road;
    }

    private int roadIndex(int local, int lower, int upper) {
        if (local < lower) {
            return roadWidth - lower + local;
        }
        return local - (upper + 1);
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

    private record Settings(int plotSize, int roadWidth, int roadOffsetX, int roadOffsetZ,
                            int plotHeight, int roadHeight,
                            int wallHeight, boolean plotBedrock, boolean placeTopBlock,
                            BlockState plotFilling, BlockState plotFloor, BlockState wallFilling,
                            BlockState wallTop, BlockState claimedWall, BlockState road,
                            BlockState roadEdge, String plotSchematic, String roadSchematic) {
        private Settings {
            if (plotSize < 16) {
                throw new IllegalArgumentException("plot_size must be at least 16: " + plotSize);
            }
            if (roadWidth < 0) {
                throw new IllegalArgumentException("road_width must not be negative: " + roadWidth);
            }
            if (plotHeight < roadHeight - 128 || plotHeight > roadHeight + 128) {
                // PlotSquared allows separate heights but keeps them near each other.
                throw new IllegalArgumentException("plot_height is too far from road_height");
            }
            if (wallHeight < 0) {
                throw new IllegalArgumentException("wall_height must not be negative");
            }
        }
    }
}
