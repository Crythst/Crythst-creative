package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;

/**
 * Permission helpers for plot protection and plot administration.
 *
 * <p>Server operators (gamemaster permission level and above) bypass plot
 * protection. A server owner can also grant the explicit
 * {@code crythst.creative.plot.bypass} node through Crythst's permission API;
 * the OP check is the vanilla fallback so a fresh server works without a
 * permission file.</p>
 */
public final class PlotPermissions {
    public static final String BYPASS = CreativePermissions.PLOT + ".bypass";

    private PlotPermissions() {
    }

    /** Whether the player may ignore plot protection and build restrictions. */
    public static boolean canBypass(ServerPlayer player) {
        if (player.level().getServer() != null
                && player.level().getServer().getPlayerList().isOp(
                new NameAndId(player.getUUID(), player.getScoreboardName()))) {
            return true;
        }
        return CreativePermissions.allowed(player, BYPASS);
    }

    /** Permission-set variant, kept separate for tests and command sources. */
    public static boolean canBypass(PermissionSet permissions) {
        return permissions.hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    /** Whether the player may build on the plot, including operator bypass. */
    public static boolean canBuild(ServerPlayer player, Plot plot) {
        return canBypass(player) || plot.canBuild(player.getUUID(), player.getScoreboardName());
    }
}
