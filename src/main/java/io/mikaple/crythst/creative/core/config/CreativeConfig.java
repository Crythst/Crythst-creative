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
            "crythst.creative.gopaint",
            "crythst.creative.resize",
            "crythst.creative.gamemode",
            "crythst.creative.servux.structure_bounding_boxes.data_provider",
            "crythst.creative.servux.litematic_data.data_provider",
            "crythst.creative.servux.litematic_data.paste",
            "crythst.creative.servux.litematic_data.task.*",
            "crythst.creative.servux.hud_data.data_provider",
            "crythst.creative.servux.hud_data.weather",
            "crythst.creative.servux.hud_data.seed",
            "crythst.creative.servux.hud_data.logger",
            "crythst.creative.servux.hud_data.logger.*",
            "crythst.creative.servux.entity_data.data_provider",
            "crythst.creative.servux.tweaks_data.data_provider",
            "crythst.creative.servux.main.easy_place"));
    /** Let headless pistons remove only their own plot's boundary wall. */
    public boolean allowHeadlessPistonBoundaryBreak = true;
    /** Keep Crythst physics bodies inside the plot they belong to. */
    public boolean plotPhysicsBounds = true;
    /** Let non-OP players use /weather and /time (with a cooldown). */
    public boolean openWeatherTimeCommands = true;
    /** Per-player cooldown for /weather and /time set/add. */
    public int weatherTimeCooldownSeconds = 120;
    /** Enable vanilla keep-inventory when the server starts. */
    public boolean defaultKeepInventory = true;
    /** Generate the dedicated server's overworld as the default superflat preset. */
    public boolean defaultOverworldSuperflat = true;
    /**
     * Cumulative playtime hours before overworld building and interaction are
     * unlocked for a player. Default permissions always stay active. Set to 0
     * to disable the overworld restriction.
     */
    public int newPlayerCooldownHours = 50;
    /** Log creative EditEngine block changes to Ledger when Ledger is installed. */
    public boolean ledgerLogging = true;
    /** Show the TAB list header/footer to players. */
    public boolean tabListEnabled = true;
    public List<String> tabHeader = new ArrayList<>(List.of(
            "&b&l✦ &f&lCRYTHST CREATIVE &b&l✦",
            "&8Fabric &7· &f26.4.1 &7· &fCreative Building Suite"));
    public List<String> tabFooter = new ArrayList<>(List.of(
            "&8&m                 &r &b服务信息 &r &8&m                 ",
            "&f玩家 &a{online}&7/&f{max} &8│ &f延迟 &a{ping}ms &8│ &f世界 &b{world}",
            "&fTPS &a{tps} &8│ &fMSPT &a{mspt}ms",
            "&7✦ &f自由创造 &7· &8愿你的建筑灵感不断 &7✦"));
    /** Override the server-list MOTD with a styled component. */
    public boolean motdEnabled = true;
    public List<String> motd = new ArrayList<>(List.of(
            "&b&l✦ Crythst Creative &b&l✦",
            "&7欢迎来到创造世界 &8· &f尽情建造你的作品"));
    public PlotWorld plotWorld = new PlotWorld();

    public static final class PlotWorld {
        // Creative server defaults: 256x256 plots, 5-wide patterned roads,
        // Y=90 (road/wall/plot heights), bedrock true.
        public int plotSize = 256;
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
        public String roadBlock = "minecraft:pale_oak_planks";
        public String roadEdgeBlock = "minecraft:gray_concrete";
        /** Default number of plots a player may own. */
        public int plotLimit = 5;
        /** Plot limit before the total playtime requirement is reached. */
        public int newPlayerPlotLimit = 1;
        /** Total playtime in hours required to unlock the full plot limit. */
        public int playtimeUnlockHours = 20;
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
                    "crythst.creative.gopaint",
                    "crythst.creative.resize",
                    "crythst.creative.gamemode",
                    "crythst.creative.servux.structure_bounding_boxes.data_provider",
                    "crythst.creative.servux.litematic_data.data_provider",
                    "crythst.creative.servux.litematic_data.paste",
                    "crythst.creative.servux.litematic_data.task.*",
                    "crythst.creative.servux.hud_data.data_provider",
                    "crythst.creative.servux.hud_data.weather",
                    "crythst.creative.servux.hud_data.seed",
                    "crythst.creative.servux.hud_data.logger",
                    "crythst.creative.servux.hud_data.logger.*",
                    "crythst.creative.servux.entity_data.data_provider",
                    "crythst.creative.servux.tweaks_data.data_provider",
                    "crythst.creative.servux.main.easy_place"));
        }
        defaultPermissions.removeIf(value -> value == null || value.isBlank());
        if (tabHeader == null) {
            tabHeader = new ArrayList<>();
        }
        tabHeader.removeIf(line -> line == null);
        if (tabFooter == null) {
            tabFooter = new ArrayList<>();
        }
        tabFooter.removeIf(line -> line == null);
        if (motd == null) {
            motd = new ArrayList<>();
        }
        motd.removeIf(line -> line == null);
        if (plotWorld == null) {
            plotWorld = new PlotWorld();
        }
        plotWorld.plotSize = Math.clamp(plotWorld.plotSize, 16, 512);
        plotWorld.roadWidth = Math.clamp(plotWorld.roadWidth, 0, 256);
        if (plotWorld.roadEdgeBlock == null || plotWorld.roadEdgeBlock.isBlank()) {
            plotWorld.roadEdgeBlock = "minecraft:gray_concrete";
        }
        plotWorld.plotLimit = Math.max(1, plotWorld.plotLimit);
        plotWorld.newPlayerPlotLimit = Math.clamp(plotWorld.newPlayerPlotLimit, 1,
                plotWorld.plotLimit);
        plotWorld.playtimeUnlockHours = Math.max(0, plotWorld.playtimeUnlockHours);
        newPlayerCooldownHours = Math.max(0, newPlayerCooldownHours);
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
        copy.defaultKeepInventory = defaultKeepInventory;
        copy.defaultOverworldSuperflat = defaultOverworldSuperflat;
        copy.newPlayerCooldownHours = newPlayerCooldownHours;
        copy.ledgerLogging = ledgerLogging;
        copy.tabListEnabled = tabListEnabled;
        copy.tabHeader = new ArrayList<>(tabHeader);
        copy.tabFooter = new ArrayList<>(tabFooter);
        copy.motdEnabled = motdEnabled;
        copy.motd = new ArrayList<>(motd);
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
        target.roadEdgeBlock = source.roadEdgeBlock;
        target.plotLimit = source.plotLimit;
        target.newPlayerPlotLimit = source.newPlayerPlotLimit;
        target.playtimeUnlockHours = source.playtimeUnlockHours;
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
