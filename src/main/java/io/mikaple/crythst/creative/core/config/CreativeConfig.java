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
    /** Fake client-side GAMEMASTER permissions for F3+F4 and the debug stick. */
    public boolean defaultVanillaPermissions = true;
    /**
     * Permission nodes granted to every player unless the server removes them.
     * Plot commands are player-facing and usable by default; server owners can
     * remove entries to restrict them through the Crythst permission module.
     */
    public List<String> defaultPermissions = new ArrayList<>(List.of(
            "crythst.creative.worldedit",
            "crythst.creative.brush",
            "crythst.creative.plot.claim",
            "crythst.creative.ast",
            "crythst.creative.arceon",
            "crythst.creative.ezedits",
            "crythst.creative.gopaint"));
    /** Let headless pistons remove only their own plot's boundary wall. */
    public boolean allowHeadlessPistonBoundaryBreak = true;
    /** Keep Crythst physics bodies inside the plot they belong to. */
    public boolean plotPhysicsBounds = true;
    /** Let non-OP players use /weather and /time (with a cooldown). */
    public boolean openWeatherTimeCommands = true;
    /** Per-player cooldown for /weather and /time set/add. */
    public int weatherTimeCooldownSeconds = 120;
    public PlotWorld plotWorld = new PlotWorld();

    public static final class PlotWorld {
        // PlotSquared Classic defaults: plot.size 42, road.width 7,
        // plot.height 62, road.height 62, wall.height 62, bedrock true.
        public int plotSize = 128;
        public int roadWidth = 5;
        public int roadOffsetX = 0;
        public int roadOffsetZ = 0;
        public int plotHeight = 90;
        public int roadHeight = 90;
        public int wallHeight = 90;
        public boolean plotBedrock = true;
        public boolean placeTopBlock = true;
        public String plotFillingBlock = "minecraft:stone";
        public String plotFloorBlock = "minecraft:grass_block";
        public String wallFillingBlock = "minecraft:stone";
        public String wallBlock = "minecraft:stone_slab";
        public String claimedWallBlock = "minecraft:quartz_slab";
        public String roadBlock = "minecraft:iron_block";
        public String biome = "minecraft:forest";
        public String plotSchematic = "";
        public String roadSchematic = "";
        public String worldGamemode = "creative";
        /** Place a claim sign on the road boundary after /plot claim and /plot auto. */
        public boolean createSigns = false;
        /** Block id for claim signs; PlotSquared uses oak_wall_sign. */
        public String signMaterial = "minecraft:oak_wall_sign";
        /** Natural mob spawning in the plot world (PlotSquared default: off). */
        public boolean naturalMobSpawning = false;
        /** Spawner-block spawning in the plot world (kept on for parity). */
        public boolean mobSpawnerSpawning = true;
        public int minBuildHeight = -64;
        public int maxBuildHeight = 319;
        public java.util.Map<String, String> defaultFlags = new java.util.LinkedHashMap<>();
        public java.util.Map<String, String> roadFlags = new java.util.LinkedHashMap<>();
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
        if (defaultPermissions == null) {
            defaultPermissions = new ArrayList<>(List.of(
                    "crythst.creative.worldedit",
                    "crythst.creative.brush",
                    "crythst.creative.plot.claim",
                    "crythst.creative.ast",
                    "crythst.creative.arceon",
                    "crythst.creative.ezedits",
                    "crythst.creative.gopaint"));
        }
        defaultPermissions.removeIf(value -> value == null || value.isBlank());
        if (plotWorld == null) {
            plotWorld = new PlotWorld();
        }
        plotWorld.plotSize = Math.clamp(plotWorld.plotSize, 16, 512);
        plotWorld.roadWidth = Math.clamp(plotWorld.roadWidth, 0, 256);
        plotWorld.plotHeight = Math.clamp(plotWorld.plotHeight, -64, 319);
        plotWorld.roadHeight = Math.clamp(plotWorld.roadHeight, -64, 319);
        plotWorld.wallHeight = Math.clamp(plotWorld.wallHeight,
                plotWorld.roadHeight, Math.min(319, plotWorld.roadHeight + 128));
        plotWorld.minBuildHeight = Math.clamp(plotWorld.minBuildHeight, -2048, 319);
        plotWorld.maxBuildHeight = Math.clamp(plotWorld.maxBuildHeight,
                plotWorld.minBuildHeight, 2048);
        if (plotWorld.signMaterial == null || plotWorld.signMaterial.isBlank()) {
            plotWorld.signMaterial = "minecraft:oak_wall_sign";
        }
        return this;
    }

    /** A copy with the same values, safe to mutate before {@code update}. */
    public CreativeConfig copy() {
        final CreativeConfig copy = new CreativeConfig();
        copy.enabledDimensions = new ArrayList<>(enabledDimensions);
        copy.defaultVanillaPermissions = defaultVanillaPermissions;
        copy.defaultPermissions = new ArrayList<>(defaultPermissions);
        copy.allowHeadlessPistonBoundaryBreak = allowHeadlessPistonBoundaryBreak;
        copy.plotPhysicsBounds = plotPhysicsBounds;
        copy.openWeatherTimeCommands = openWeatherTimeCommands;
        copy.weatherTimeCooldownSeconds = weatherTimeCooldownSeconds;
        final PlotWorld source = plotWorld;
        final PlotWorld target = new PlotWorld();
        target.plotSize = source.plotSize;
        target.roadWidth = source.roadWidth;
        target.roadOffsetX = source.roadOffsetX;
        target.roadOffsetZ = source.roadOffsetZ;
        target.plotHeight = source.plotHeight;
        target.roadHeight = source.roadHeight;
        target.wallHeight = source.wallHeight;
        target.plotBedrock = source.plotBedrock;
        target.placeTopBlock = source.placeTopBlock;
        target.plotFillingBlock = source.plotFillingBlock;
        target.plotFloorBlock = source.plotFloorBlock;
        target.wallFillingBlock = source.wallFillingBlock;
        target.wallBlock = source.wallBlock;
        target.claimedWallBlock = source.claimedWallBlock;
        target.roadBlock = source.roadBlock;
        target.biome = source.biome;
        target.plotSchematic = source.plotSchematic;
        target.roadSchematic = source.roadSchematic;
        target.worldGamemode = source.worldGamemode;
        target.createSigns = source.createSigns;
        target.signMaterial = source.signMaterial;
        target.naturalMobSpawning = source.naturalMobSpawning;
        target.mobSpawnerSpawning = source.mobSpawnerSpawning;
        target.minBuildHeight = source.minBuildHeight;
        target.maxBuildHeight = source.maxBuildHeight;
        target.defaultFlags = new java.util.LinkedHashMap<>(source.defaultFlags);
        target.roadFlags = new java.util.LinkedHashMap<>(source.roadFlags);
        copy.plotWorld = target;
        return copy;
    }
}
