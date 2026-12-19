package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.api.world.WorldRegion;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.integration.fabric.network.RegionTickSync;
import io.mikaple.crythst.integration.fabric.network.SubtickServerNetworking;
import io.mikaple.crythst.integration.minecraft.world.RegionTickControl;
import io.mikaple.crythst.integration.minecraft.world.RegionTickManager;
import io.mikaple.crythst.integration.minecraft.world.WorldRuntime;
import io.mikaple.crythst.integration.minecraft.world.subtick.SubtickSession;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Plot-local subtick breakpoints.
 *
 * <p>While breakpoint mode is armed, a left-click on a block inside the
 * current frozen plot captures that block's exact {@link BlockState} and
 * starts rapid autostep. The rapid stepper executes pending updates inside the
 * plot and stops autostep as soon as the captured block state changes. The
 * click is consumed by the breakpoint tool, so selecting a breakpoint never
 * breaks the block.</p>
 *
 * <p>Breakpoints are intentionally transient: unfreezing, stopping the subtick
 * session, deleting the plot, disconnecting or stopping the server clears
 * them.</p>
 */
public final class PlotSubtickBreakpoints {
    /**
     * Maximum number of concrete updates executed for one breakpoint during a
     * single server tick. Keeps a large redstone cascade from freezing the
     * server while still advancing thousands of updates per second.
     */
    public static final int MAX_UPDATES_PER_TICK = 1024;

    private static final Map<UUID, ArmedMode> ARMED_PLAYERS = new LinkedHashMap<>();
    private static final Map<ServerLevel, Map<String, Breakpoint>> TARGETS =
            new IdentityHashMap<>();
    private static final AtomicBoolean REGISTERED = new AtomicBoolean();

    private PlotSubtickBreakpoints() {
    }

    /** Registers the left-click listener, tick stepper and cleanup hooks once. */
    public static void registerEvents() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        AttackBlockCallback.EVENT.register(PlotSubtickBreakpoints::attackBlock);
        ServerTickEvents.END_LEVEL_TICK.register(PlotSubtickBreakpoints::tickLevel);
        ServerLevelEvents.UNLOAD.register((server, level) -> clearLevel(level));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                setArmed(handler.player.getUUID(), false));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    /** Whether the player has enabled breakpoint placement mode. */
    public static synchronized boolean isArmed(UUID playerId) {
        return playerId != null && ARMED_PLAYERS.containsKey(playerId);
    }

    /** Enables or disables breakpoint placement mode for one player. */
    public static synchronized void setArmed(UUID playerId, boolean armed) {
        if (playerId == null) {
            return;
        }
        if (armed) {
            ARMED_PLAYERS.putIfAbsent(playerId, ArmedMode.ANY);
        } else {
            ARMED_PLAYERS.remove(playerId);
        }
    }

    /** Arms breakpoint placement for one frozen plot region. */
    public static synchronized void arm(ServerPlayer player, ServerLevel level,
                                        String regionName) {
        if (player == null || level == null || regionName == null) {
            return;
        }
        ARMED_PLAYERS.put(player.getUUID(),
                new ArmedMode(level.dimension(), regionName));
    }

    /** Disarms breakpoint placement for a plot region in a level. */
    public static synchronized void unarm(ServerLevel level, String regionName) {
        if (level == null || regionName == null) {
            return;
        }
        ARMED_PLAYERS.entrySet().removeIf(entry -> {
            final ArmedMode mode = entry.getValue();
            return mode.dimension() != null
                    && mode.dimension().equals(level.dimension())
                    && regionName.equals(mode.regionName());
        });
    }

    private static synchronized boolean armedFor(UUID playerId, ServerLevel level,
                                                 String regionName) {
        final ArmedMode mode = ARMED_PLAYERS.get(playerId);
        if (mode == null) {
            return false;
        }
        return mode.dimension() == null
                || (mode.dimension().equals(level.dimension())
                && (mode.regionName() == null
                || mode.regionName().equals(regionName)));
    }

    /** Returns the active breakpoint for a plot region, or {@code null}. */
    public static synchronized Breakpoint breakpoint(ServerLevel level, String regionName) {
        final Map<String, Breakpoint> targets = TARGETS.get(level);
        return targets == null || regionName == null ? null : targets.get(regionName);
    }

    /**
     * Installs (or replaces) the breakpoint for the frozen plot in
     * {@code plot}. Rapid autostep is enabled immediately.
     */
    public static Breakpoint setBreakpoint(PlotSubtickCommands.PlotContext plot,
                                           BlockPos pos, UUID owner) {
        final BlockState expected = plot.level().getBlockState(pos);
        final SubtickSession session = plot.session();
        final Map<String, Breakpoint> targets;
        synchronized (PlotSubtickBreakpoints.class) {
            targets = TARGETS.computeIfAbsent(plot.level(),
                    ignored -> new LinkedHashMap<>());
            final Breakpoint previous = targets.remove(plot.region().name());
            if (previous != null) {
                restoreSession(session, previous);
            }
            final Breakpoint next = new Breakpoint(plot.region().name(),
                    pos.immutable(), expected, owner,
                    session.autoStepEnabled(), session.autoStopOnBlockChange(),
                    plot.level().getGameTime());
            targets.put(plot.region().name(), next);
            session.setAutoStopOnBlockChange(false);
            session.setAutoStep(true);
            return next;
        }
    }

    /**
     * Clears the breakpoint and restores the previous autostep/autostop
     * settings, if the plot still has an active subtick session.
     */
    public static boolean clear(ServerLevel level, String regionName) {
        final Breakpoint removed;
        synchronized (PlotSubtickBreakpoints.class) {
            final Map<String, Breakpoint> targets = TARGETS.get(level);
            if (targets == null || regionName == null) {
                return false;
            }
            removed = targets.remove(regionName);
            if (targets.isEmpty()) {
                TARGETS.remove(level);
            }
        }
        if (removed == null) {
            return false;
        }
        final WorldRuntime runtime = WorldRuntime.getIfPresent(level);
        final SubtickSession session = runtime == null ? null
                : runtime.tickManager().activeSession(regionName);
        if (session != null && session.active()) {
            restoreSession(session, removed);
        }
        notifyChanged(level, true);
        return true;
    }

    /** Clears every breakpoint and armed mode for a level (level unload / stop). */
    public static void clearLevel(ServerLevel level) {
        if (level == null) {
            return;
        }
        synchronized (PlotSubtickBreakpoints.class) {
            TARGETS.remove(level);
            final ResourceKey<Level> dimension = level.dimension();
            ARMED_PLAYERS.entrySet().removeIf(entry ->
                    entry.getValue().dimension() != null
                            && entry.getValue().dimension().equals(dimension));
        }
    }

    /** Drops all transient breakpoint state. */
    public static synchronized void reset() {
        ARMED_PLAYERS.clear();
        TARGETS.clear();
    }

    /** Left-click entry point; consumes the click only while breakpoint mode is armed. */
    private static InteractionResult attackBlock(Player player, Level level,
                                                 InteractionHand hand, BlockPos pos,
                                                 Direction direction) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)
                || pos == null || !isArmed(serverPlayer.getUUID())) {
            return InteractionResult.PASS;
        }
        final PlotSubtickCommands.PlotContext plot;
        try {
            plot = PlotSubtickCommands.requireFrozenPlot(serverPlayer);
        } catch (CommandSyntaxException error) {
            setArmed(serverPlayer.getUUID(), false);
            Messages.send(serverPlayer, Messages.error(
                    error.getRawMessage().getString()
                            + " (breakpoint mode disabled)"));
            return InteractionResult.SUCCESS;
        }
        if (!armedFor(serverPlayer.getUUID(), plot.level(), plot.region().name())) {
            // The player moved to another plot (or the old plot was unfrozen):
            // never intercept clicks for a region that no longer owns the mode.
            setArmed(serverPlayer.getUUID(), false);
            return InteractionResult.PASS;
        }
        if (!plot.region().bounds().contains(pos)) {
            Messages.send(serverPlayer, Messages.error(
                    "Breakpoint must be inside the current plot"));
            return InteractionResult.SUCCESS;
        }

        final Breakpoint installed = setBreakpoint(plot, pos, serverPlayer.getUUID());
        SubtickServerNetworking.broadcast(plot.level());
        RegionTickSync.notifyChanged(plot.level());
        Messages.send(serverPlayer, Messages.success(
                "Subtick breakpoint set at " + formatPos(installed.pos())
                        + " = " + installed.expectedState()
                        + " | autostep rapid ON (up to "
                        + MAX_UPDATES_PER_TICK + " updates/tick until this block state changes)"));
        return InteractionResult.SUCCESS;
    }

    /** Advances every armed breakpoint in the level as far as its per-tick budget allows. */
    private static void tickLevel(ServerLevel level) {
        final Map<String, Breakpoint> targets;
        synchronized (PlotSubtickBreakpoints.class) {
            final Map<String, Breakpoint> current = TARGETS.get(level);
            if (current == null || current.isEmpty()) {
                return;
            }
            targets = new LinkedHashMap<>(current);
        }
        final WorldRuntime runtime = WorldRuntime.getIfPresent(level);
        if (runtime == null) {
            clearLevel(level);
            return;
        }
        final RegionTickManager manager = runtime.tickManager();
        for (Map.Entry<String, Breakpoint> entry : targets.entrySet()) {
            final String regionName = entry.getKey();
            final Breakpoint breakpoint = entry.getValue();
            if (!isCurrent(level, regionName, breakpoint)) {
                continue;
            }
            try {
                advance(level, runtime, manager, regionName, breakpoint);
            } catch (RuntimeException error) {
                clearBreakpoint(level, manager, regionName, breakpoint);
                final ServerPlayer owner = owner(level, breakpoint);
                if (owner != null) {
                    Messages.send(owner, Messages.error(
                            "Subtick breakpoint stopped after an error: "
                                    + error.getMessage()));
                }
                notifyChanged(level, true);
            }
        }
    }

    private static void advance(ServerLevel level, WorldRuntime runtime,
                                RegionTickManager manager, String regionName,
                                Breakpoint breakpoint) {
        final WorldRegion region = runtime.region(regionName).orElse(null);
        if (region == null || !region.enabled()) {
            clearBreakpoint(level, manager, regionName, breakpoint);
            return;
        }
        final RegionTickControl control = runtime.tickControl(regionName);
        final SubtickSession session = manager.activeSession(regionName);
        if (!control.frozen() || session == null || !session.active()) {
            clearBreakpoint(level, manager, regionName, breakpoint);
            return;
        }

        final BlockState beforeStep = level.getBlockState(breakpoint.pos());
        if (!sameState(beforeStep, breakpoint.expectedState())) {
            finishBreakpoint(level, manager, regionName, breakpoint, beforeStep, 0);
            return;
        }
        if (!session.autoStepEnabled()) {
            return;
        }

        int updates = 0;
        while (updates < MAX_UPDATES_PER_TICK) {
            if (!session.active() || !session.autoStepEnabled()) {
                break;
            }
            final RegionTickManager.UpdateResult result =
                    manager.stepUpdatesNow(region, 1);
            if (result.updates() == 0) {
                break;
            }
            updates++;
            final BlockState now = level.getBlockState(breakpoint.pos());
            if (!sameState(now, breakpoint.expectedState())) {
                finishBreakpoint(level, manager, regionName, breakpoint, now, updates);
                return;
            }
        }
        if (updates > 0) {
            notifyChanged(level, true);
        }
    }

    private static void finishBreakpoint(ServerLevel level, RegionTickManager manager,
                                         String regionName, Breakpoint breakpoint,
                                         BlockState newState, int updatesThisTick) {
        removeTarget(level, regionName, breakpoint);
        final SubtickSession session = manager.activeSession(regionName);
        if (session != null && session.active()) {
            session.setAutoStep(false);
            session.setAutoStopOnBlockChange(breakpoint.previousAutoStop());
        }
        notifyChanged(level, true);
        final ServerPlayer owner = owner(level, breakpoint);
        if (owner != null) {
            Messages.send(owner, Messages.success(
                    "Subtick breakpoint hit at " + formatPos(breakpoint.pos())
                            + " | " + breakpoint.expectedState() + " -> " + newState
                            + " | autostep OFF"
                            + (updatesThisTick > 0
                            ? " | advanced " + updatesThisTick + " update(s) this tick"
                            : "")));
        }
    }

    private static void clearBreakpoint(ServerLevel level, RegionTickManager manager,
                                        String regionName, Breakpoint breakpoint) {
        if (!removeTarget(level, regionName, breakpoint)) {
            return;
        }
        unarm(level, regionName);
        final SubtickSession session = manager.activeSession(regionName);
        if (session != null && session.active()) {
            restoreSession(session, breakpoint);
        }
        notifyChanged(level, true);
    }

    private static boolean removeTarget(ServerLevel level, String regionName,
                                        Breakpoint breakpoint) {
        synchronized (PlotSubtickBreakpoints.class) {
            final Map<String, Breakpoint> targets = TARGETS.get(level);
            if (targets == null || targets.get(regionName) != breakpoint) {
                return false;
            }
            targets.remove(regionName);
            if (targets.isEmpty()) {
                TARGETS.remove(level);
            }
            return true;
        }
    }

    private static boolean isCurrent(ServerLevel level, String regionName,
                                     Breakpoint breakpoint) {
        synchronized (PlotSubtickBreakpoints.class) {
            final Map<String, Breakpoint> targets = TARGETS.get(level);
            return targets != null && targets.get(regionName) == breakpoint;
        }
    }

    private static void restoreSession(SubtickSession session, Breakpoint breakpoint) {
        if (session == null || !session.active()) {
            return;
        }
        session.setAutoStopOnBlockChange(breakpoint.previousAutoStop());
        session.setAutoStep(breakpoint.previousAutoStep());
    }

    private static ServerPlayer owner(ServerLevel level, Breakpoint breakpoint) {
        if (level.getServer() == null || breakpoint.owner() == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(breakpoint.owner());
    }

    private static void notifyChanged(ServerLevel level, boolean broadcastSubtick) {
        if (broadcastSubtick) {
            SubtickServerNetworking.broadcast(level);
        }
        RegionTickSync.notifyChanged(level);
    }

    static boolean sameState(BlockState current, BlockState expected) {
        return current == expected
                || (current != null && current.equals(expected));
    }

    static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    /**
     * One armed breakpoint: the exact position and block state to watch, plus
     * the autostep settings restored when the breakpoint is cancelled.
     */
    public record Breakpoint(String regionName, BlockPos pos, BlockState expectedState,
                             UUID owner, boolean previousAutoStep,
                             boolean previousAutoStop, long createdAtGameTime) {
        public Breakpoint {
            if (regionName == null || pos == null || expectedState == null) {
                throw new IllegalArgumentException("incomplete breakpoint");
            }
        }

        public String describe() {
            return formatPos(pos) + "=" + expectedState;
        }
    }

    private record ArmedMode(ResourceKey<Level> dimension, String regionName) {
        private static final ArmedMode ANY = new ArmedMode(null, null);
    }
}
