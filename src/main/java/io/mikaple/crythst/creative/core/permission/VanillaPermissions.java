package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client-side vanilla permission sync for F3+F4 and the debug stick.
 *
 * <p>Vanilla clients learn their permission level through the player entity
 * event ids 24-28. The server normally only sends these to opped players. We
 * send a fake GAMEMASTER event to default players so the client enables the
 * creative gamemode switcher and debug stick UI; server-side plot and command
 * checks still apply.</p>
 */
public final class VanillaPermissions {
    /** Entity event id that makes LocalPlayer use LevelBasedPermissionSet.GAMEMASTER. */
    public static final byte GAMEMASTER_EVENT = 26;

    private VanillaPermissions() {
    }

    public static boolean allows(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        final var server = player.level().getServer();
        if (server != null && server.getPlayerList().isOp(player.nameAndId())) {
            return true;
        }
        return CreativeConfigs.get().defaultVanillaPermissions
                && NewPlayerCooldown.hasFullAccess(player);
    }

    public static void sync(ServerPlayer player) {
        if (allows(player)) {
            player.connection.send(new ClientboundEntityEventPacket(player, GAMEMASTER_EVENT));
        }
    }
}
