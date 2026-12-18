package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.api.perm.Perms;
import io.mikaple.crythst.creative.axiom.AxiomConfigs;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.Set;

/** Axiom permission checks with parent/wildcard inheritance. */
public final class AxiomPermissions {
    private static final Set<String> DEFAULT_NODES = Set.of(
            "axiom.use",
            "axiom.allow_copying_other_plots",
            "axiom.can_import_blocks",
            "axiom.can_export_blocks");
    private static final Set<String> DEFAULT_PARENTS = Set.of(
            "axiom.chunk",
            "axiom.build",
            "axiom.editor",
            "axiom.player",
            "axiom.world",
            "axiom.capability",
            "axiom.tool",
            "axiom.builder_tool");

    private AxiomPermissions() {
    }

    /** Direct operator-list check; independent of the permission provider. */
    public static boolean isOperator(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        final var server = player.level().getServer();
        return server != null && server.getPlayerList().isOp(player.nameAndId());
    }

    /** Whether the player should receive the unrestricted {@code axiom.all} set. */
    public static boolean hasAll(ServerPlayer player) {
        return isOperator(player)
                || Perms.has(player, "axiom.all")
                || Perms.has(player, "axiom.*");
    }

    public static boolean allowed(ServerPlayer player, String node) {
        if (isOperator(player) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        }
        final String normalized = normalize(node);
        if (Perms.has(player, normalized) || Perms.has(player, "*")
                || Perms.has(player, "axiom.all") || Perms.has(player, "axiom.*")) {
            return true;
        }
        // axiom.default is a curated subset, not a global wildcard. In
        // particular it must not silently grant entity/blueprint/annotation
        // or dangerous permissions. Non-OP players receive this subset by
        // default; servers that want explicit-only permissions can set
        // defaultPermissions=false in axiom.json.
        if ((AxiomConfigs.get().defaultPermissions || Perms.has(player, "axiom.default"))
                && (DEFAULT_NODES.contains(normalized)
                || DEFAULT_PARENTS.stream().anyMatch(parent ->
                        normalized.startsWith(parent + ".")))) {
            return true;
        }
        String parent = normalized;
        while (parent.contains(".")) {
            parent = parent.substring(0, parent.lastIndexOf('.'));
            if (Perms.has(player, parent) || Perms.has(player, parent + ".*")) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String node) {
        if (node == null) {
            return "";
        }
        String normalized = node.trim().toLowerCase(java.util.Locale.ROOT);
        while (normalized.endsWith(".*")) {
            normalized = normalized.substring(0, normalized.length() - 2);
        }
        return normalized;
    }
}
