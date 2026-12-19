package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.api.perm.Perms;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * Permission checks shared by every port.
 *
 * <p>Crythst's permission model is the source of truth when configured.
 * Vanilla permission level 2 (gamemaster/op) is accepted as a fallback so a
 * fresh single-player world or test server does not need a config file before
 * building.</p>
 *
 * <p>Default permissions are withheld for new players until the configured
 * playtime cooling-off period (default 50 hours) finishes; explicit grants and
 * operators are unaffected.</p>
 */
public final class CreativePermissions {
    public static final String ROOT = "crythst.creative";
    public static final String WORLD_EDIT = ROOT + ".worldedit";
    public static final String BRUSH = ROOT + ".brush";
    public static final String PLOT = ROOT + ".plot";
    /**
     * Allows changing balance-sensitive plot flags (keep-inventory, feed/heal,
     * flight, game mode, teleport/exit rules and entity caps). Not granted by
     * default; ordinary plot owners only get the claim permission.
     */
    public static final String PLOT_FLAG_ADMIN = PLOT + ".flag.admin";
    public static final String AXIOM = ROOT + ".axiom";
    public static final String AST = ROOT + ".ast";
    public static final String ARCEON = ROOT + ".arceon";
    public static final String EZEDITS = ROOT + ".ezedits";
    public static final String GOPAINT = ROOT + ".gopaint";
    public static final String ESSENTIAL = ROOT + ".essential";
    /** Warp management, heal/feed/speed/repair and other staff utilities. */
    public static final String ESSENTIAL_ADMIN = ESSENTIAL + ".admin";
    public static final String GSIT = ROOT + ".gsit";
    public static final String RESIZE = ROOT + ".resize";
    public static final String GAMEMODE = ROOT + ".gamemode";
    public static final String AUTH_ADMIN = ROOT + ".auth.admin";
    public static final String SERVUX = ROOT + ".servux";

    private CreativePermissions() {
    }

    public static boolean allowed(CommandSourceStack source, String node) {
        if (source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || defaultAllowed(source, node)) {
            return true;
        }
        return Perms.has(source, node);
    }

    /** Config-only default check, used where no player context is available. */
    public static boolean defaultAllowed(String node) {
        for (String entry : CreativeConfigs.get().defaultPermissions) {
            if (entry.equals(node) || entry.equals("*")) {
                return true;
            }
            if (entry.endsWith(".*")) {
                final String prefix = entry.substring(0, entry.length() - 2);
                if (node.equals(prefix) || node.startsWith(prefix + ".")) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean defaultAllowed(CommandSourceStack source, String node) {
        if (!defaultAllowed(node)) {
            return false;
        }
        return !(source.getEntity() instanceof ServerPlayer player)
                || NewPlayerCooldown.hasFullAccess(player);
    }

    public static boolean defaultAllowed(ServerPlayer player, String node) {
        return defaultAllowed(node)
                && (player == null || NewPlayerCooldown.hasFullAccess(player));
    }

    public static boolean allowed(ServerPlayer player, String node) {
        if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                || defaultAllowed(player, node)) {
            return true;
        }
        return Perms.has(player, node);
    }
}
