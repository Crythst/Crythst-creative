package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.world.RegionBounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotTest {
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath("minecraft", "overworld"));

    @Test
    void aliasesWriteCanonicalFlags() {
        final Plot plot = new Plot(1L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64),
                UUID.randomUUID(), "owner");
        plot.setFlag("build", "false");
        assertEquals("false", plot.flagValue("world.blocks.trusted_only"));
        assertFalse(plot.booleanFlag("world.blocks.trusted_only"));
        assertTrue(plot.flags().containsKey("world.blocks.trusted_only"));
        assertFalse(plot.flags().containsKey("build"));
    }

    @Test
    void defaultFlagIsReturnedWhenNoOverrideExists() {
        final Plot plot = new Plot(2L, OVERWORLD,
                new RegionBounds(0, 0, 15, 15, 0, 64),
                UUID.randomUUID(), "owner");
        assertTrue(plot.booleanFlag("interaction.blocks.use"));
        assertFalse(plot.booleanFlag("damage.players.pvp"));
    }

    @Test
    void nbtRoundTripKeepsOwnerMembersAndFlags() {
        final UUID owner = UUID.randomUUID();
        final UUID friend = UUID.randomUUID();
        final Plot plot = new Plot(3L, OVERWORLD,
                new RegionBounds(-8, -8, 8, 8, -16, 80), owner, "owner");
        plot.trust(friend);
        plot.setFlag("hostile", "true");
        plot.setAlias("spawn");
        final Plot copy = Plot.fromTag(plot.toTag());
        assertEquals(plot.id(), copy.id());
        assertEquals(owner, copy.owner());
        assertTrue(copy.isTrusted(friend));
        assertTrue(copy.booleanFlag("entities.hostile.spawn"));
        assertEquals("spawn", copy.alias());
    }
}
