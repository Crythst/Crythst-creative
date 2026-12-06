package io.mikaple.crythst.creative.plot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotFlagPolicyTest {
    @Test
    void keepsPlayerStateFlagsAdminOnly() {
        assertTrue(PlotFlagPolicy.adminOnly("player.death.keep-inventory"));
        assertTrue(PlotFlagPolicy.adminOnly("player.feed.interval"));
        assertTrue(PlotFlagPolicy.adminOnly("player.heal.interval"));
        assertTrue(PlotFlagPolicy.adminOnly("player.gamemode.owner"));
        assertTrue(PlotFlagPolicy.adminOnly("damage.player.receive.deny"));
    }

    @Test
    void allowsOwnersToUseFlightAndGuestGamemode() {
        assertFalse(PlotFlagPolicy.adminOnly("movement.flight.mode"));
        assertFalse(PlotFlagPolicy.adminOnly("player.gamemode.guest"));
    }

    @Test
    void keepsBuildingFlagsAvailableToOwners() {
        assertFalse(PlotFlagPolicy.adminOnly("build.block.place.allowlist"));
        assertFalse(PlotFlagPolicy.adminOnly("world.growth.crop.allow"));
        assertFalse(PlotFlagPolicy.adminOnly("notify.plot.greeting"));
        assertFalse(PlotFlagPolicy.adminOnly(null));
    }
}
