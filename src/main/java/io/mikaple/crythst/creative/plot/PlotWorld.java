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

    private PlotWorld() {
    }

    public static boolean isPlotWorld(Level level) {
        return level != null && level.dimension().equals(DIMENSION);
    }

    public static CreativeConfig.PlotWorld settings() {
        return CreativeConfigs.get().plotWorld;
    }

    public static int cellSize(CreativeConfig.PlotWorld settings) {
        return settings.plotSize + settings.roadWidth;
    }

    public static Cell cellAt(int blockX, int blockZ) {
        return cellAt(blockX, blockZ, settings());
    }

    public static Cell cellAt(int blockX, int blockZ, CreativeConfig.PlotWorld settings) {
        final int size = cellSize(settings);
        final int cellX = Math.floorDiv(blockX, size);
        final int cellZ = Math.floorDiv(blockZ, size);
        final int localX = Math.floorMod(blockX, size);
        final int localZ = Math.floorMod(blockZ, size);
        final boolean road = localX >= settings.plotSize || localZ >= settings.plotSize;
        return new Cell(cellX, cellZ, road);
    }

    /** Inclusive plot bounds for a cell. */
    public static io.mikaple.crythst.api.world.RegionBounds bounds(Cell cell) {
        final CreativeConfig.PlotWorld settings = settings();
        final int size = cellSize(settings);
        final int minX = cell.x() * size;
        final int minZ = cell.z() * size;
        return new io.mikaple.crythst.api.world.RegionBounds(
                minX, minZ, minX + settings.plotSize - 1, minZ + settings.plotSize - 1,
                settings.floorY, settings.floorY + settings.wallHeight + 1);
    }

    public static BlockPos home(Cell cell) {
        final CreativeConfig.PlotWorld settings = settings();
        final int size = cellSize(settings);
        return new BlockPos(cell.x() * size + settings.plotSize / 2,
                settings.floorY + 1 + settings.wallHeight,
                cell.z() * size + settings.plotSize / 2);
    }

    public record Cell(int x, int z, boolean road) {
        /** Centre block of the plot (road cells return the road centre). */
        public BlockPos center() {
            return home(this);
        }
    }
}
