package io.mikaple.crythst.creative.core.config;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON config for the whole creative suite, backed by Crythst's config API.
 *
 * <p>Defaults: overworld and the dedicated plot world are enabled; the Nether
 * and End are opt-in. Plot generation settings are read by
 * {@code PlotWorldGenerator} when a dimension references
 * {@code crythst_creative:plots}.</p>
 */
public final class CreativeConfig {
    public List<String> enabledDimensions = new ArrayList<>(List.of(
            "minecraft:overworld", "crythst_creative:plot"));
    public PlotWorld plotWorld = new PlotWorld();

    public static final class PlotWorld {
        public int plotSize = 32;
        public int roadWidth = 8;
        public int floorY = 64;
        public int roadY = 63;
        public int wallHeight = 0;
        public String baseBlock = "minecraft:stone";
        public String fillerBlock = "minecraft:dirt";
        public String floorBlock = "minecraft:grass_block";
        public String roadBlock = "minecraft:smooth_stone";
        public String wallBlock = "minecraft:stone_bricks";
    }

    public CreativeConfig sanitise() {
        if (enabledDimensions == null) {
            enabledDimensions = new ArrayList<>(List.of(
                    "minecraft:overworld", "crythst_creative:plot"));
        }
        enabledDimensions.removeIf(value -> value == null || value.isBlank());
        if (enabledDimensions.isEmpty()) {
            enabledDimensions.add("minecraft:overworld");
            enabledDimensions.add("crythst_creative:plot");
        }
        if (plotWorld == null) {
            plotWorld = new PlotWorld();
        }
        plotWorld.plotSize = Math.clamp(plotWorld.plotSize, 16, 512);
        plotWorld.roadWidth = Math.clamp(plotWorld.roadWidth, 0, 256);
        plotWorld.wallHeight = Math.clamp(plotWorld.wallHeight, 0, 64);
        plotWorld.floorY = Math.clamp(plotWorld.floorY, -64, 319);
        plotWorld.roadY = Math.clamp(plotWorld.roadY, -64, Math.max(-64, plotWorld.floorY - 1));
        return this;
    }

    /** A copy with the same values, safe to mutate before {@code update}. */
    public CreativeConfig copy() {
        final CreativeConfig copy = new CreativeConfig();
        copy.enabledDimensions = new ArrayList<>(enabledDimensions);
        final PlotWorld source = plotWorld;
        final PlotWorld target = new PlotWorld();
        target.plotSize = source.plotSize;
        target.roadWidth = source.roadWidth;
        target.floorY = source.floorY;
        target.roadY = source.roadY;
        target.wallHeight = source.wallHeight;
        target.baseBlock = source.baseBlock;
        target.fillerBlock = source.fillerBlock;
        target.floorBlock = source.floorBlock;
        target.roadBlock = source.roadBlock;
        target.wallBlock = source.wallBlock;
        copy.plotWorld = target;
        return copy;
    }
}
