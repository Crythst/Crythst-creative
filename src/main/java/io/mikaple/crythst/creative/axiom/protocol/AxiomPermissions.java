package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.api.perm.Perms;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** Axiom permission checks with parent/wildcard inheritance. */
public final class AxiomPermissions {
    private AxiomPermissions() {
    }

    public static boolean allowed(ServerPlayer player, String node) {
        if (Commands.LEVEL_GAMEMASTERS.check(player.permissions())) {
            return true;
        }
        if (Perms.has(player, node)) {
            return true;
        }
        if (Perms.has(player, "axiom.all") || Perms.has(player, "axiom.default")
                || Perms.has(player, "axiom.*")) {
            return true;
        }
        String parent = node;
        while (parent.contains(".")) {
            parent = parent.substring(0, parent.lastIndexOf('.'));
            if (Perms.has(player, parent) || Perms.has(player, parent + ".*")) {
                return true;
            }
        }
        return false;
    }
}
