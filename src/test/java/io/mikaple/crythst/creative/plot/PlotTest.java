package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.math.Aabb;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotTest {
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "overworld"));

    @Test
    void plotWorldAllowsPortalCreationButNotInOtherCustomDimensions() {
        assertTrue(PlotWorld.allowsPortalCreation(PlotWorld.DIMENSION));
        assertTrue(PlotWorld.allowsPortalCreation(OVERWORLD));
        assertTrue(PlotWorld.allowsPortalCreation(
                ResourceKey.create(Registries.DIMENSION,
                        Identifier.fromNamespaceAndPath("minecraft", "the_nether"))));
        assertFalse(PlotWorld.allowsPortalCreation(
                ResourceKey.create(Registries.DIMENSION,
                        Identifier.fromNamespaceAndPath("example", "custom"))));
    }

    @Test
    void plotWorldBoundsAreFullHeightColumns() {
        final RegionBounds bounds = PlotWorld.bounds(new PlotWorld.Cell(0, 0, false),
                new io.mikaple.crythst.creative.core.config.CreativeConfig.PlotWorld());
        assertFalse(bounds.hasYRange(), "plot bounds must not constrain Y");

        final Plot plot = new Plot(4L, PlotWorld.DIMENSION, bounds,
                UUID.randomUUID(), "owner");
        assertFalse(plot.bounds().hasYRange());
        assertTrue(plot.contains(new BlockPos(bounds.west(), 1000, bounds.north())));
        assertTrue(plot.contains(new BlockPos(bounds.east(), -1000, bounds.south())));
        assertFalse(plot.contains(new BlockPos(bounds.west() - 1, 100, bounds.north())));
    }

    @Test
    void storeFindsPlotOverlappingASweptAabb() {
        final PlotStore store = new PlotStore();
        store.create(OVERWORLD, RegionBounds.xzOnly(0, 0, 9, 9),
                UUID.randomUUID(), "owner");

        assertTrue(store.overlapping(new Aabb(
                new Vector3d(-1.0, 0.0, -1.0),
                new Vector3d(1.0, 1.0, 1.0))).isPresent(),
                "a box straddling the west edge must be adopted");
        assertFalse(store.overlapping(new Aabb(
                new Vector3d(10.0, 0.0, 1.0),
                new Vector3d(12.0, 1.0, 2.0))).isPresent(),
                "a shared edge is not a positive-area overlap");
    }

    @Test
    void plotWorldDropsLegacyYRangeFromSavedData() {
        final Plot plot = new Plot(5L, PlotWorld.DIMENSION,
                new RegionBounds(0, 0, 15, 15, -64, 320),
                UUID.randomUUID(), "owner");
        assertFalse(plot.bounds().hasYRange());
        assertTrue(plot.contains(new BlockPos(8, 2_000, 8)));
    }

    @Test
    void nameFallbackKeepsAccessAfterOfflineUuidChange() {
        final UUID oldOwner = UUID.randomUUID();
        final Plot plot = new Plot(6L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64), oldOwner, "Alice");
        assertTrue(plot.isOwner(UUID.randomUUID(), "alice"));
        assertFalse(plot.isOwner(UUID.randomUUID(), "Bob"));

        final UUID oldFriend = UUID.randomUUID();
        plot.trust(oldFriend, "Bob");
        assertTrue(plot.canBuild(UUID.randomUUID(), "bob"));
        assertTrue(plot.isTrusted(oldFriend));

        final Plot copy = Plot.fromTag(plot.toTag());
        assertTrue(copy.canBuild(UUID.randomUUID(), "Alice"));
        assertTrue(copy.canBuild(UUID.randomUUID(), "Bob"));

        copy.untrust(UUID.randomUUID(), "Bob");
        assertFalse(copy.canBuild(oldFriend, "Bob"));
    }

    @Test
    void nameFallbackAppliesToDeniedPlayers() {
        final Plot plot = new Plot(7L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64),
                UUID.randomUUID(), "owner");
        plot.deny(UUID.randomUUID(), "Griefer");
        assertTrue(plot.isDenied(UUID.randomUUID(), "griefer"));
        assertFalse(plot.isDenied(UUID.randomUUID(), "Friend"));
    }

    @Test
    void aliasesWriteCanonicalFlags() {
        final Plot plot = new Plot(1L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64),
                UUID.randomUUID(), "owner");
        plot.setFlag("pvp", "true");
        assertEquals("true", plot.flagValue("damage.player-vs-player.allow"));
        assertTrue(plot.booleanFlag("damage.player-vs-player.allow"));
        assertTrue(plot.flags().containsKey("damage.player-vs-player.allow"));
        assertFalse(plot.flags().containsKey("pvp"));
    }

    @Test
    void defaultFlagIsReturnedWhenNoOverrideExists() {
        final Plot plot = new Plot(2L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64),
                UUID.randomUUID(), "owner");
        assertFalse(plot.booleanFlag("interact.device.allow"));
        assertFalse(plot.booleanFlag("damage.player-vs-player.allow"));
    }

    @Test
    void nbtRoundTripKeepsOwnerMembersAndFlags() {
        final UUID owner = UUID.randomUUID();
        final UUID friend = UUID.randomUUID();
        final Plot plot = new Plot(3L, OVERWORLD,
                new RegionBounds(-8, -8, 8, 8, -16, 80), owner, "owner");
        plot.trust(friend);
        plot.setFlag("hostile-attack", "true");
        plot.setAlias("spawn");
        final Plot copy = Plot.fromTag(plot.toTag());
        assertEquals(plot.id(), copy.id());
        assertEquals(owner, copy.owner());
        assertTrue(copy.isTrusted(friend));
        assertTrue(copy.booleanFlag("damage.entity.hostile.allow"));
        assertEquals("spawn", copy.alias());
    }

    @Test
    void mergedCellsSurviveNbtRoundTrip() {
        final Plot plot = new Plot(8L, OVERWORLD,
                new RegionBounds(0, 0, 31, 15, -16, 80), UUID.randomUUID(), "owner");
        plot.setMergedCells(java.util.List.of(
                new Plot.CellRef(0, 0), new Plot.CellRef(1, 0)));
        final Plot copy = Plot.fromTag(plot.toTag());
        assertEquals(2, copy.mergedCells().size());
        assertEquals(new Plot.CellRef(0, 0), copy.mergedCells().get(0));
        assertEquals(new Plot.CellRef(1, 0), copy.mergedCells().get(1));

        copy.setMergedCells(java.util.List.of());
        assertTrue(Plot.fromTag(copy.toTag()).mergedCells().isEmpty());
    }

    @Test
    void absorbKeepsExistingMetadataAndFillsGaps() {
        final UUID owner = UUID.randomUUID();
        final UUID friend = UUID.randomUUID();
        final Plot main = new Plot(9L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, -16, 80), owner, "owner");
        final Plot other = new Plot(10L, OVERWORLD,
                new RegionBounds(16, 0, 31, 15, -16, 80), owner, "owner");
        main.setFlag("pvp", "true");
        other.setFlag("pvp", "false");
        other.setFlag("explosion", "false");
        main.trust(friend, "Friend");
        other.deny(UUID.randomUUID(), "Griefer");

        main.absorb(other);

        assertTrue(main.booleanFlag("damage.player-vs-player.allow"),
                "the receiving plot's override must win");
        assertFalse(main.booleanFlag("explosion"));
        assertTrue(main.isTrusted(friend));
        assertTrue(main.isDenied(UUID.randomUUID(), "Griefer"));
    }

    @Test
    void settingBoundsMovesThePlot() {
        final Plot plot = new Plot(11L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, -16, 80), UUID.randomUUID(), "owner");
        plot.setBounds(new RegionBounds(0, 0, 31, 15, -16, 80));
        assertTrue(plot.contains(new BlockPos(31, 0, 15)));
        assertFalse(plot.contains(new BlockPos(32, 0, 15)));
    }

    @Test
    void mergedCellListIsUsableWithoutReadingTheConfig() {
        final Plot plot = new Plot(12L, OVERWORLD,
                new RegionBounds(0, 0, 31, 15, -16, 80), UUID.randomUUID(), "owner");
        plot.setMergedCells(java.util.List.of(
                new Plot.CellRef(0, 0),
                new Plot.CellRef(1, 0),
                new Plot.CellRef(1, 0)));
        final java.util.List<PlotWorld.Cell> cells = PlotMergeService.cellsOf(plot);
        assertEquals(java.util.List.of(
                new PlotWorld.Cell(0, 0, false),
                new PlotWorld.Cell(1, 0, false)), cells);
    }
}
