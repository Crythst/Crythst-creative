package io.mikaple.crythst.creative.plot;

import java.util.Set;

/**
 * Flags that can unbalance a creative server and therefore require the
 * {@code crythst.creative.plot.flag.admin} permission instead of plain plot
 * ownership.
 *
 * <p>These flags change player state (inventory, health, hunger, flight, game
 * mode), teleport/leave rules or damage immunity. Ordinary plot owners can
 * still use the building and environment flags, but not grant themselves
 * survival-style advantages.</p>
 */
public final class PlotFlagPolicy {
    private static final Set<String> ADMIN_ONLY = Set.of(
            "player.death.keep-inventory",
            "player.feed.interval",
            "player.heal.interval",
            "player.gamemode.owner",
            "player.gamemode.guest",
            "movement.flight.mode",
            "movement.player.forcefield.allow",
            "movement.plot.exit.deny",
            "movement.teleport.deny-group",
            "movement.portal.travel.deny",
            "damage.player.receive.deny",
            "entity.cap.animal",
            "entity.cap.total",
            "entity.cap.hostile",
            "entity.cap.misc",
            "entity.cap.mob",
            "entity.cap.vehicle");

    private PlotFlagPolicy() {
    }

    public static boolean adminOnly(String flagId) {
        return flagId != null && ADMIN_ONLY.contains(flagId);
    }
}
