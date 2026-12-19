package io.mikaple.crythst.creative.plot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shared, side-effect free flag lookups used by the protection mixins and the
 * player flag runtime.
 *
 * <p>A missing plot means "no plot restriction" so unclaimed terrain in a
 * normal dimension keeps vanilla behaviour. In the plot world the explicit
 * protection guards handle roads and walls; flags only apply to claimed
 * plots.</p>
 */
public final class PlotFlagRules {
    private PlotFlagRules() {
    }

    /** The plot at this position, or {@code null} when the position is unclaimed. */
    public static Plot at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        return PlotManager.get(server).at(pos).orElse(null);
    }

    /** True when no plot claims the position, or the plot allows the flag. */
    public static boolean allows(Level level, BlockPos pos, String flag) {
        final Plot plot = at(level, pos);
        return plot == null || plot.booleanFlag(flag);
    }

    /** True only when a plot claims the position and the flag is disabled. */
    public static boolean disabled(Level level, BlockPos pos, String flag) {
        final Plot plot = at(level, pos);
        return plot != null && !plot.booleanFlag(flag);
    }

    /** True only when a plot claims the position and the deny flag is enabled. */
    public static boolean denied(Level level, BlockPos pos, String flag) {
        final Plot plot = at(level, pos);
        return plot != null && plot.booleanFlag(flag);
    }

    public static String value(Level level, BlockPos pos, String flag) {
        final Plot plot = at(level, pos);
        return plot == null ? null : plot.flagValue(flag);
    }

    /** World-level plot settings honoured by the spawn mixins. */
    public static boolean naturalMobSpawning(ServerLevel level) {
        if (!PlotWorld.isPlotWorld(level)) {
            return true;
        }
        return PlotWorld.settings().naturalMobSpawning;
    }

    public static boolean mobSpawnerSpawning(ServerLevel level) {
        if (!PlotWorld.isPlotWorld(level)) {
            return true;
        }
        return PlotWorld.settings().mobSpawnerSpawning;
    }

    /** Axis-aligned box covering a plot column. */
    public static AABB box(Plot plot) {
        final var bounds = plot.bounds();
        return new AABB(bounds.west(), bounds.minY(), bounds.north(),
                bounds.east() + 1.0, bounds.maxY() + 1.0, bounds.south() + 1.0);
    }

    /** Whether the player counts as a member (owner or trusted) of the plot. */
    public static boolean member(Plot plot, ServerPlayer player) {
        return plot.canBuild(player.getUUID(), player.getScoreboardName());
    }

    /** PlotSquared's deny-teleport groups. */
    public static boolean matchesGroup(Plot plot, ServerPlayer player, String group) {
        if (group == null) {
            return false;
        }
        final boolean owner = plot.isOwner(player.getUUID(), player.getScoreboardName());
        final boolean trusted = plot.isTrusted(player.getUUID(), player.getScoreboardName());
        return switch (group.toLowerCase(java.util.Locale.ROOT)) {
            case "members" -> owner || trusted;
            case "trusted" -> trusted;
            case "nonmembers" -> !(owner || trusted);
            case "nontrusted" -> !trusted;
            case "nonowners" -> !owner;
            default -> false;
        };
    }

    /** Whether a teleport into this level/position is denied for the player. */
    public static boolean teleportDenied(ServerLevel level, Vec3 destination, ServerPlayer player) {
        final Plot plot = at(level, BlockPos.containing(destination));
        if (plot == null) {
            return false;
        }
        final String group = plot.flagValue("movement.teleport.deny-group");
        return matchesGroup(plot, player, group);
    }

    /** Whether visiting is denied for an untrusted player. */
    public static boolean visitDenied(Plot plot, ServerPlayer player) {
        return !plot.booleanFlag("access.plot.untrusted-visit.allow")
                && !member(plot, player);
    }

    /**
     * Applies the per-plot entity caps to a spawn attempt.
     *
     * @return {@code true} when the entity should not be added
     */
    public static boolean exceedsEntityCap(ServerLevel level, Entity entity) {
        if (entity instanceof ServerPlayer) {
            return false;
        }
        final Plot plot = at(level, entity.blockPosition());
        if (plot == null) {
            return false;
        }
        final int totalCap = plot.intFlag("entity.cap.total");
        final int mobCap = plot.intFlag("entity.cap.mob");
        final int vehicleCap = plot.intFlag("entity.cap.vehicle");
        final MobCategory category = entity.getType().getCategory();
        final int categoryCap = plot.intFlag(switch (category) {
            case MONSTER -> "entity.cap.hostile";
            case MISC -> "entity.cap.misc";
            case CREATURE, AMBIENT, AXOLOTLS, UNDERGROUND_WATER_CREATURE,
                 WATER_CREATURE, WATER_AMBIENT -> "entity.cap.animal";
        });
        final boolean needsMob = entity instanceof Mob && mobCap != Integer.MAX_VALUE;
        final boolean needsVehicle = entity instanceof VehicleEntity
                && vehicleCap != Integer.MAX_VALUE;
        if (totalCap == Integer.MAX_VALUE && !needsMob && !needsVehicle
                && categoryCap == Integer.MAX_VALUE) {
            return false;
        }
        final List<Entity> entities = level.getEntities((Entity) null, box(plot),
                candidate -> !(candidate instanceof ServerPlayer));
        if (entities.size() >= totalCap) {
            return true;
        }
        if (needsMob && entities.stream().filter(Mob.class::isInstance).count() >= mobCap) {
            return true;
        }
        if (needsVehicle && entities.stream().filter(VehicleEntity.class::isInstance).count()
                >= vehicleCap) {
            return true;
        }
        if (categoryCap == Integer.MAX_VALUE) {
            return false;
        }
        return entities.stream()
                .filter(candidate -> candidate.getType().getCategory() == category)
                .count() >= categoryCap;
    }

    /** Parses a PlotSquared timed flag ({@code seconds amount}). */
    public static int[] parseTimed(String raw) {
        if (raw == null || raw.isBlank()) {
            return new int[]{0, 0};
        }
        final String[] parts = raw.trim().split("\\s+");
        final int seconds = parseInt(parts[0], 0);
        final int amount = parts.length > 1 ? parseInt(parts[1], 1) : 1;
        return new int[]{Math.max(0, seconds), Math.max(0, amount)};
    }

    private static int parseInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
