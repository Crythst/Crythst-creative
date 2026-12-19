package io.mikaple.crythst.creative.core.permission;

import io.mikaple.crythst.api.perm.Perms;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.Level;

/**
 * New-player overworld build/interaction cooling-off period.
 *
 * <p>Until cumulative {@code PLAY_TIME} reaches
 * {@code newPlayerCooldownHours} (default 50 hours), players cannot build or
 * interact in the overworld. Their normal {@code defaultPermissions}, vanilla
 * client permissions and everything outside the overworld keep working.
 * Operators and explicit permission grants (for example
 * {@code crythst.creative.plot.bypass}) bypass the restriction.</p>
 */
public final class NewPlayerCooldown {
    private static final long TICKS_PER_HOUR = 20L * 3600L;

    private NewPlayerCooldown() {
    }

    public static long requiredTicks(int hours) {
        return Math.max(0, hours) * TICKS_PER_HOUR;
    }

    public static boolean isCoolingDown(long playtimeTicks, int hours) {
        return playtimeTicks < requiredTicks(hours);
    }

    public static long playtimeTicks(ServerPlayer player) {
        if (player == null) {
            return Long.MAX_VALUE;
        }
        final var stat = Stats.CUSTOM.get(Stats.PLAY_TIME);
        return Math.max(0L, player.getStats().getValue(stat));
    }

    /** Whether the player bypasses the cooling-off period (OP or explicit bypass node). */
    public static boolean bypasses(ServerPlayer player) {
        if (player == null) {
            return true;
        }
        if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        }
        return Perms.has(player, CreativePermissions.PLOT + ".bypass")
                || Perms.has(player, CreativePermissions.ROOT + ".*");
    }

    /** True in the overworld while the player is still in the cooling-off period. */
    public static boolean restricted(ServerPlayer player) {
        return player != null
                && restrictedIn(player, player.level().dimension());
    }

    /** True when editing or interacting in the given dimension is restricted. */
    public static boolean restrictedIn(ServerPlayer player, ResourceKey<Level> dimension) {
        if (player == null || bypasses(player)) {
            return false;
        }
        return restrictedInOverworld(dimension, playtimeTicks(player));
    }

    public static boolean restrictedInOverworld(ResourceKey<Level> dimension, long playtimeTicks) {
        return isOverworld(dimension)
                && isCoolingDown(playtimeTicks,
                CreativeConfigs.get().newPlayerCooldownHours);
    }

    public static boolean isOverworld(ResourceKey<Level> dimension) {
        if (dimension == null) {
            return false;
        }
        final Identifier id = dimension.identifier();
        return id.getNamespace().equals("minecraft") && id.getPath().equals("overworld");
    }

    public static long remainingTicks(ServerPlayer player) {
        final long required = requiredTicks(CreativeConfigs.get().newPlayerCooldownHours);
        return Math.max(0L, required - playtimeTicks(player));
    }
}
