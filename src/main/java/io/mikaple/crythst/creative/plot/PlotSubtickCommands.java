package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.api.world.WorldRegion;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.plot.tick.PlotTickRegions;
import io.mikaple.crythst.integration.fabric.network.RegionTickSync;
import io.mikaple.crythst.integration.fabric.network.SubtickServerNetworking;
import io.mikaple.crythst.integration.minecraft.world.RegionTickControl;
import io.mikaple.crythst.integration.minecraft.world.RegionTickManager;
import io.mikaple.crythst.integration.minecraft.world.WorldRuntime;
import io.mikaple.crythst.integration.minecraft.world.subtick.SubtickEvent;
import io.mikaple.crythst.integration.minecraft.world.subtick.SubtickSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

/**
 * Plot-local subtick controls for trusted plot members.
 *
 * <p>The command mirrors Crythst's {@code /regiontick <region> subtick}
 * behaviour on the plot the player is standing in. The plot tick region must
 * be frozen with {@code /plot tick freeze}. The first subtick command lazily
 * starts the live subtick session for that plot; unfreezing the plot tick
 * region stops the session again.</p>
 */
public final class PlotSubtickCommands {
    private static final SimpleCommandExceptionType NO_PLOT =
            new SimpleCommandExceptionType(Component.literal("No plot at your position"));
    private static final SimpleCommandExceptionType NOT_TRUSTED =
            new SimpleCommandExceptionType(Component.literal("You are not trusted on this plot"));
    private static final SimpleCommandExceptionType NOT_FROZEN =
            new SimpleCommandExceptionType(Component.literal(
                    "The plot tick region is not frozen; use /plot tick freeze first"));
    private static final SimpleCommandExceptionType DISABLED =
            new SimpleCommandExceptionType(Component.literal(
                    "The plot tick region is disabled"));

    private PlotSubtickCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("subtick")
                .executes(PlotSubtickCommands::query)
                .then(Commands.literal("step")
                        .executes(context -> step(context, 1))
                        .then(Commands.argument("count", IntegerArgument.integer(1, 1000))
                                .executes(context -> step(context,
                                        IntegerArgument.getInteger(context, "count")))))
                .then(Commands.literal("autostep")
                        .executes(PlotSubtickCommands::toggleAutoStep))
                .then(Commands.literal("autostop")
                        .executes(PlotSubtickCommands::toggleAutoStop))
                .then(Commands.literal("autodelay")
                        .executes(PlotSubtickCommands::autoDelayQuery)
                        .then(Commands.argument("seconds",
                                        FloatArgument.floatArg(0.01F, 60.0F))
                                .executes(PlotSubtickCommands::autoDelay)))
                .then(Commands.literal("breakpoint")
                        .executes(PlotSubtickCommands::toggleBreakpoint)
                        .then(Commands.literal("on")
                                .executes(context -> setBreakpointMode(context, true)))
                        .then(Commands.literal("off")
                                .executes(context -> setBreakpointMode(context, false)))
                        .then(Commands.literal("clear")
                                .executes(PlotSubtickCommands::clearBreakpoint))
                        .then(Commands.literal("status")
                                .executes(PlotSubtickCommands::breakpointStatus))));
    }

    private static int step(CommandContext<CommandSourceStack> context, int count)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final RegionTickManager.UpdateResult result =
                plot.runtime().tickManager().stepUpdatesNow(plot.region(), count);
        broadcast(plot);
        RegionTickSync.notifyChanged(plot.level());
        Messages.send(plot.player(), Messages.success(
                "Subtick " + plot.region().name() + " update-by-update | "
                        + result.summary()
                        + (result.updates() == 0
                        ? " (no pending updates; place/change a block or schedule a tick inside the plot)"
                        : "")));
        final List<SubtickEvent> events = result.events();
        if (!events.isEmpty()) {
            final SubtickEvent last = events.get(events.size() - 1);
            Messages.send(plot.player(), Messages.info(
                    "phase=" + last.phase() + " last: " + last.describe()
                            + (last.detail().isBlank() ? "" : " | " + last.detail())));
        }
        return Math.max(1, result.updates());
    }

    private static int toggleAutoStep(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final SubtickSession session = plot.session();
        final boolean enabled = !session.autoStepEnabled();
        session.setAutoStep(enabled);
        broadcast(plot);
        Messages.send(plot.player(), Messages.success(
                "Subtick autostep " + (enabled ? "ON" : "OFF")
                        + " for " + plot.region().name()
                        + " | delay=" + session.autoDelayMillis() + "ms"
                        + " stopOnBlockChange=" + session.autoStopOnBlockChange()));
        return 1;
    }

    private static int toggleAutoStop(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final SubtickSession session = plot.session();
        final boolean enabled = !session.autoStopOnBlockChange();
        session.setAutoStopOnBlockChange(enabled);
        broadcast(plot);
        Messages.send(plot.player(), Messages.success(
                "Subtick autostep stops on block change: " + (enabled ? "ON" : "OFF")
                        + " for " + plot.region().name()
                        + (enabled ? "" : " (continues through block changes)")));
        return 1;
    }

    private static int autoDelay(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final float seconds = FloatArgument.getFloat(context, "seconds");
        final int millis = Math.max(10, Math.min(60_000, Math.round(seconds * 1000.0F)));
        plot.session().setAutoDelayMillis(millis);
        broadcast(plot);
        Messages.send(plot.player(), Messages.success(
                "Subtick autodelay for " + plot.region().name() + " set to "
                        + String.format(Locale.ROOT, "%.3fs", millis / 1000.0)));
        return 1;
    }

    private static int autoDelayQuery(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        Messages.send(plot.player(), Messages.info(
                "Subtick autodelay for " + plot.region().name() + " is "
                        + String.format(Locale.ROOT, "%.3fs",
                        plot.session().autoDelayMillis() / 1000.0)));
        return 1;
    }

    private static int toggleBreakpoint(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final boolean enabled = !PlotSubtickBreakpoints.isArmed(plot.player().getUUID());
        return applyBreakpointMode(plot, enabled);
    }

    private static int setBreakpointMode(CommandContext<CommandSourceStack> context,
                                         boolean enabled) throws CommandSyntaxException {
        return applyBreakpointMode(requireFrozenPlot(context), enabled);
    }

    private static int applyBreakpointMode(PlotContext plot, boolean enabled) {
        final boolean changed = PlotSubtickBreakpoints.isArmed(plot.player().getUUID()) != enabled;
        if (enabled) {
            PlotSubtickBreakpoints.arm(plot.player(), plot.level(), plot.region().name());
        } else {
            PlotSubtickBreakpoints.setArmed(plot.player().getUUID(), false);
        }
        if (!enabled && changed) {
            if (PlotSubtickBreakpoints.clear(plot.level(), plot.region().name())) {
                broadcast(plot);
            }
        }
        Messages.send(plot.player(), Messages.success(
                "Subtick breakpoint mode " + (enabled ? "ON" : "OFF")
                        + " for " + plot.region().name()
                        + (enabled
                        ? " | left-click a block to set a breakpoint; autostep rapidly advances until that block state changes"
                        : "")));
        return 1;
    }

    private static int clearBreakpoint(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final boolean cleared = PlotSubtickBreakpoints.clear(
                plot.level(), plot.region().name());
        PlotSubtickBreakpoints.unarm(plot.level(), plot.region().name());
        if (cleared) {
            broadcast(plot);
        }
        Messages.send(plot.player(), Messages.success(
                cleared
                        ? "Subtick breakpoint cleared for " + plot.region().name()
                                + " | breakpoint mode OFF"
                        : "No active subtick breakpoint for " + plot.region().name()
                                + " | breakpoint mode OFF"));
        return 1;
    }

    private static int breakpointStatus(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        sendBreakpointStatus(plot.player(), plot);
        return 1;
    }

    private static int query(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final PlotContext plot = requireFrozenPlot(context);
        final SubtickSession session = plot.session();
        final PlotSubtickBreakpoints.Breakpoint breakpoint =
                PlotSubtickBreakpoints.breakpoint(plot.level(), plot.region().name());
        Messages.send(plot.player(), Messages.info(
                "Subtick " + plot.region().name()
                        + " active update=" + session.update()
                        + " tick=" + session.gameTime()
                        + " events=" + session.eventCount()
                        + " pendingUpdates=" + plot.runtime().tickManager()
                        .pendingUpdates(plot.region().name())
                        + " autostep=" + (session.autoStepEnabled() ? "on" : "off")
                        + " autodelay=" + String.format(Locale.ROOT, "%.3fs",
                        session.autoDelayMillis() / 1000.0)
                        + " autoStopOnBlockChange="
                        + (session.autoStopOnBlockChange() ? "on" : "off")
                        + " frozen=" + plot.control().frozen()
                        + " breakpointMode="
                        + (PlotSubtickBreakpoints.isArmed(plot.player().getUUID()) ? "on" : "off")
                        + " breakpoint="
                        + (breakpoint == null ? "none" : breakpoint.describe())));
        return 1;
    }

    private static void sendBreakpointStatus(ServerPlayer player, PlotContext plot) {
        final PlotSubtickBreakpoints.Breakpoint breakpoint =
                PlotSubtickBreakpoints.breakpoint(plot.level(), plot.region().name());
        Messages.send(player, Messages.info(
                "Subtick breakpoint for " + plot.region().name()
                        + ": mode="
                        + (PlotSubtickBreakpoints.isArmed(player.getUUID()) ? "on" : "off")
                        + " target="
                        + (breakpoint == null ? "none" : breakpoint.describe())
                        + " | left-click a block while mode is on to set or replace it"));
    }

    /**
     * Resolves the current plot, checks trust and freeze, and lazily starts the
     * live subtick session so the subtick subcommands work directly after
     * {@code /plot tick freeze}.
     */
    private static PlotContext requireFrozenPlot(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return requireFrozenPlot(CommandSupport.player(context));
    }

    static PlotContext requireFrozenPlot(ServerPlayer player)
            throws CommandSyntaxException {
        final Plot plot = PlotManager.get(player.level()).at(player.blockPosition())
                .orElseThrow(NO_PLOT::create);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final WorldRegion region = PlotTickRegions.sync(player.level(), plot);
        if (!region.enabled()) {
            throw DISABLED.create();
        }
        final ServerLevel level = player.level();
        final WorldRuntime runtime = WorldRuntime.get(level);
        final RegionTickControl control = runtime.tickControl(region.name());
        if (!control.frozen()) {
            throw NOT_FROZEN.create();
        }
        final RegionTickManager manager = runtime.tickManager();
        SubtickSession session = manager.activeSession(region.name());
        if (session == null) {
            session = manager.startSubtick(region);
            runtime.put(region.withTickSettings(
                    RegionTickControl.activeSettings(region.tickSettings())));
            SubtickServerNetworking.broadcast(level);
            RegionTickSync.notifyChanged(level);
        }
        return new PlotContext(player, level, runtime, region, control, session);
    }

    private static void broadcast(PlotContext plot) {
        SubtickServerNetworking.broadcast(plot.level());
    }

    record PlotContext(ServerPlayer player, ServerLevel level, WorldRuntime runtime,
                       WorldRegion region, RegionTickControl control,
                       SubtickSession session) {
    }
}
