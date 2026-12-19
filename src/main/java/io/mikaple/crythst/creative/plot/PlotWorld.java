package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Constants and cell math for the dedicated plot world. */
public final class PlotWorld {
    public static final Identifier DIMENSION_ID =
            Identifier.fromNamespaceAndPath(CrythstCreative.MOD_ID, "plot");
    public static final ResourceKey<Level> DIMENSION =
            ResourceKey.create(Registries.DIMENSION, DIMENSION_ID);
    public static final Identifier GENERATOR_ID =
            Identifier.fromNamespaceAndPath(CrythstCreative.MOD_ID, "plots");
    private static final ResourceKey<Level> OVERWORLD_KEY = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "overworld"));
    private static final ResourceKey<Level> NETHER_KEY = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "the_nether"));

    private PlotWorld() {
    }

    public static boolean isPlotWorld(Level level) {
        return level != null && level.dimension().equals(DIMENSION);
    }

    public static boolean isPlotDimension(ResourceKey<Level> dimension) {
        return DIMENSION.equals(dimension);
    }

    /**
     * Dimensions where fire may light a Nether portal. Vanilla only allows the
     * overworld and Nether, so the plot world needs an explicit exception.
     */
    public static boolean allowsPortalCreation(ResourceKey<Level> dimension) {
        return DIMENSION.equals(dimension)
                || OVERWORLD_KEY.equals(dimension)
                || NETHER_KEY.equals(dimension);
    }

    public static boolean allowsPortalCreation(Level level) {
        return level != null && allowsPortalCreation(level.dimension());
    }

    public static CreativeConfig.PlotWorld settings() {
        return CreativeConfigs.get().plotWorld;
    }

    /** Total road band width between plot interiors, including both wall stripes. */
    public static int roadBandWidth(CreativeConfig.PlotWorld settings) {
        return settings.roadWidth == 0 ? 0 : settings.roadWidth + 2;
    }

    public static int cellSize(CreativeConfig.PlotWorld settings) {
        return settings.plotSize + roadBandWidth(settings);
    }

    public static int pathLower(CreativeConfig.PlotWorld settings) {
        if (settings.roadWidth == 0) {
            return -1;
        }
        return roadBandWidth(settings) / 2;
    }

    public static int pathUpper(CreativeConfig.PlotWorld settings) {
        return settings.roadWidth == 0 ? settings.plotSize + 1
                : pathLower(settings) + settings.plotSize + 1;
    }

    public static Kind kindAt(int localX, int localZ, CreativeConfig.PlotWorld settings) {
        if (settings.roadWidth == 0) {
            return Kind.PLOT;
        }
        final int lower = pathLower(settings);
        final int upper = pathUpper(settings);
        final boolean roadX = localX < lower || localX > upper;
        final boolean roadZ = localZ < lower || localZ > upper;
        if (roadX || roadZ) {
            return Kind.ROAD;
        }
        final boolean wallX = localX == lower || localX == upper;
        final boolean wallZ = localZ == lower || localZ == upper;
        return wallX || wallZ ? Kind.WALL : Kind.PLOT;
    }

    /** Kind of a world column in the current plot settings. */
    public static Kind kindAtWorld(int blockX, int blockZ, CreativeConfig.PlotWorld settings) {
        final int size = cellSize(settings);
        final int localX = Math.floorMod(blockX - settings.roadOffsetX, size);
        final int localZ = Math.floorMod(blockZ - settings.roadOffsetZ, size);
        return kindAt(localX, localZ, settings);
    }

    /** Whether this column is plot boundary/wall or a road. */
    public static boolean isInfrastructure(int blockX, int blockZ,
                                           CreativeConfig.PlotWorld settings) {
        final Kind kind = kindAtWorld(blockX, blockZ, settings);
        return kind == Kind.WALL || kind == Kind.ROAD;
    }

    /** Whether this world position is plot boundary/wall or a road. */
    public static boolean isInfrastructure(Level level, BlockPos pos) {
        if (level == null || !isPlotWorld(level)) {
            return false;
        }
        if (!isInfrastructure(pos.getX(), pos.getZ(), settings())) {
            return false;
        }
        // A merged plot covers the road/wall strip between its original
        // cells. Those blocks are ordinary plot floor now, so they must not
        // keep the global infrastructure protection.
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            return PlotManager.get(server).at(pos).isEmpty();
        }
        return true;
    }

    /**
     * Resolves the road surface block for a cell-local coordinate.
     * The outer edge columns use {@code roadEdgeBlock}; the middle columns use
     * {@code roadBlock}. For the default 5-wide road this is 3 pale-oak planks
     * between 2 gray-concrete edge blocks.
     */
    public static net.minecraft.world.level.block.state.BlockState roadState(
            CreativeConfig.PlotWorld settings, int localX, int localZ) {
        if (settings.roadWidth <= 0) {
            return blockState(settings.roadBlock);
        }
        final int lower = pathLower(settings);
        final int upper = pathUpper(settings);
        final int width = settings.roadWidth;
        final boolean roadX = localX < lower || localX > upper;
        final boolean roadZ = localZ < lower || localZ > upper;
        if (!roadX && !roadZ) {
            return blockState(settings.roadBlock);
        }
        final int indexX = roadX ? roadIndex(localX, lower, upper, width) : -1;
        final int indexZ = roadZ ? roadIndex(localZ, lower, upper, width) : -1;
        final boolean edge = (roadX && (indexX == 0 || indexX == width - 1))
                || (roadZ && (indexZ == 0 || indexZ == width - 1));
        return blockState(edge ? settings.roadEdgeBlock : settings.roadBlock);
    }

    public static net.minecraft.world.level.block.state.BlockState roadStateAtWorld(
            CreativeConfig.PlotWorld settings, int blockX, int blockZ) {
        final int size = cellSize(settings);
        final int localX = Math.floorMod(blockX - settings.roadOffsetX, size);
        final int localZ = Math.floorMod(blockZ - settings.roadOffsetZ, size);
        return roadState(settings, localX, localZ);
    }

    private static int roadIndex(int local, int lower, int upper, int width) {
        if (local < lower) {
            // The left part of this cell belongs to the road strip crossing
            // the previous cell boundary.
            return width - lower + local;
        }
        return local - (upper + 1);
    }

    public static Cell cellAt(int blockX, int blockZ) {
        return cellAt(blockX, blockZ, settings());
    }

    public static Cell cellAt(int blockX, int blockZ, CreativeConfig.PlotWorld settings) {
        final int size = cellSize(settings);
        final int cellX = Math.floorDiv(blockX - settings.roadOffsetX, size);
        final int cellZ = Math.floorDiv(blockZ - settings.roadOffsetZ, size);
        final int localX = Math.floorMod(blockX - settings.roadOffsetX, size);
        final int localZ = Math.floorMod(blockZ - settings.roadOffsetZ, size);
        return new Cell(cellX, cellZ, kindAt(localX, localZ, settings) != Kind.PLOT);
    }

    public static io.mikaple.crythst.api.world.RegionBounds bounds(Cell cell) {
        return bounds(cell, settings());
    }

    /**
     * Inclusive plot bounds for a cell.
     *
     * <p>Plots are full-height columns: the claim covers every Y level, so the
     * bounds deliberately carry no vertical range. Vertical limits belong to
     * build-height checks, not to plot ownership or protection.</p>
     */
    public static io.mikaple.crythst.api.world.RegionBounds bounds(
            Cell cell, CreativeConfig.PlotWorld settings) {
        final int size = cellSize(settings);
        final int minX = cell.x() * size + settings.roadOffsetX + pathLower(settings);
        final int minZ = cell.z() * size + settings.roadOffsetZ + pathLower(settings);
        return io.mikaple.crythst.api.world.RegionBounds.xzOnly(
                minX + 1, minZ + 1,
                minX + settings.plotSize, minZ + settings.plotSize);
    }

    public static BlockPos home(Cell cell) {
        final CreativeConfig.PlotWorld settings = settings();
        final int size = cellSize(settings);
        final int local = pathLower(settings) + 1 + (settings.plotSize - 1) / 2;
        return new BlockPos(cell.x() * size + settings.roadOffsetX + local,
                settings.plotHeight + 1,
                cell.z() * size + settings.roadOffsetZ + local);
    }

    public enum Kind {
        PLOT, WALL, ROAD
    }

    public static net.minecraft.world.level.block.state.BlockState blockState(String id) {
        final Identifier location = Identifier.tryParse(id);
        if (location == null) {
            return net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        }
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(location)
                .map(net.minecraft.world.level.block.Block::defaultBlockState)
                .orElse(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    }

    /** Wall-top positions surrounding a claimed plot interior. */
    public static java.util.List<BlockPos> wallTopPositions(
            io.mikaple.crythst.api.world.RegionBounds bounds, CreativeConfig.PlotWorld settings) {
        final java.util.List<BlockPos> positions = new java.util.ArrayList<>();
        final int y = settings.wallHeight + 1;
        final int minX = bounds.west() - 1;
        final int maxX = bounds.east() + 1;
        final int minZ = bounds.north() - 1;
        final int maxZ = bounds.south() + 1;
        for (int x = minX; x <= maxX; x++) {
            positions.add(new BlockPos(x, y, minZ));
            positions.add(new BlockPos(x, y, maxZ));
        }
        for (int z = minZ + 1; z < maxZ; z++) {
            positions.add(new BlockPos(minX, y, z));
            positions.add(new BlockPos(maxX, y, z));
        }
        return positions;
    }

    public record Cell(int x, int z, boolean road) {
        /** Centre block of the plot (road cells return the road centre). */
        public BlockPos center() {
            return home(this);
        }
    }
}
