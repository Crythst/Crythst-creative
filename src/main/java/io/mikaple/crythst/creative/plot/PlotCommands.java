package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.TimeArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.integration.minecraft.world.WorldEditor;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.plot.flag.PlotFlag;
import io.mikaple.crythst.creative.plot.tick.PlotTickRegions;
import io.mikaple.crythst.api.world.RegionTickSettings;
import io.mikaple.crythst.api.world.WorldRegion;
import io.mikaple.crythst.integration.fabric.network.RegionTickSync;
import io.mikaple.crythst.integration.fabric.network.SubtickServerNetworking;
import io.mikaple.crythst.integration.minecraft.world.RegionGlassMarkerService;
import io.mikaple.crythst.integration.minecraft.world.RegionTickControl;
import io.mikaple.crythst.integration.minecraft.world.WorldRuntime;
import io.mikaple.crythst.integration.minecraft.world.subtick.SubtickMarkerService;
import io.mikaple.crythst.creative.plot.flag.PlotFlagRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Plot commands that work on existing terrain.
 *
 * <p>The plot world is shipped as a datapack dimension. Claiming, membership,
 * flags, merging/unmerging, info, visit, home, terrain components and
 * plot-local schematics all operate on ordinary world regions. Area-wide
 * administration commands still wait for a fuller area model.</p>
 */
public final class PlotCommands {
    private static final SimpleCommandExceptionType NO_PLOT =
            new SimpleCommandExceptionType(Component.literal("No plot at your position"));
    private static final SimpleCommandExceptionType NOT_OWNER =
            new SimpleCommandExceptionType(Component.literal("Only the plot owner can do that"));
    private static final SimpleCommandExceptionType NOT_TRUSTED =
            new SimpleCommandExceptionType(Component.literal("You are not trusted on this plot"));
    private static final SimpleCommandExceptionType ADMIN_FLAG =
            new SimpleCommandExceptionType(Component.literal(
                    "That flag is restricted to server admins"));
    private static final DynamicCommandExceptionType UNKNOWN_FLAG =
            new DynamicCommandExceptionType(name -> Component.literal("Unknown plot flag: " + name));
    private static final DynamicCommandExceptionType UNKNOWN_PLAYER =
            new DynamicCommandExceptionType(name -> Component.literal("Player not online: " + name));
    private static final List<String> PLOT_ROOT_ALIASES = List.of("plots", "plotme", "plotsquared",
            "plot2", "p2", "ps", "2", "plotz", "ap");
    private static final java.util.Set<String> PLOT_ROOTS = java.util.Set.of(
            "plot", "p", "plots", "plotme", "plotsquared", "plot2", "p2", "ps", "2",
            "plotz", "ap");

    private PlotCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("plot")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel())))
                .then(Commands.literal("claim").executes(PlotCommands::claim))
                .then(Commands.literal("set")
                        .then(Commands.argument("component", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    for (String value : List.of("floor", "wall", "road",
                                            "all", "air", "main", "middle", "outline",
                                            "border", "biome")) {
                                        builder.suggest(value);
                                    }
                                    return builder.buildFuture();
                                }))
                                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                        .suggests(CommandSuggestions.serverOnly(CommandSuggestions::pattern))
                                        .executes(PlotCommands::setComponent))))
                .then(Commands.literal("info").executes(PlotCommands::info))
                .then(Commands.literal("list").executes(PlotCommands::list))
                .then(Commands.literal("home")
                        .executes(PlotCommands::home)
                        .then(Commands.argument("number", IntegerArgument.integer(1, 100000))
                                .executes(PlotCommands::homeNumber)))
                .then(Commands.literal("visit")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(PlotCommands::visit)))
                .then(Commands.literal("add")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> trust(context, true))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> trust(context, false))))
                .then(Commands.literal("trust")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> trust(context, true))))
                .then(Commands.literal("untrust")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> trust(context, false))))
                .then(Commands.literal("deny")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> deny(context, true))))
                .then(Commands.literal("undeny")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> deny(context, false))))
                .then(Commands.literal("setowner")
                        .then(Commands.argument("player", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(PlotCommands::setOwner)))
                .then(Commands.literal("alias")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(PlotCommands::alias)))
                .then(Commands.literal("delete")
                        .executes(context -> delete(context, false))
                        .then(Commands.literal("confirm")
                                .executes(context -> delete(context, true))))
                .then(Commands.literal("clear").executes(PlotCommands::clear))
                .then(Commands.literal("flag").executes(PlotCommands::listFlags)
                        .then(Commands.literal("list").executes(PlotCommands::listFlags)
                                .then(Commands.argument("category", net.minecraft.commands.arguments.StringArgument.word())
                                        .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                            for (String category : PlotFlagRegistry.byCategory().keySet()) {
                                                builder.suggest(category);
                                            }
                                            return builder.buildFuture();
                                        }))
                                        .executes(PlotCommands::listFlags)
                                        .then(Commands.argument("page",
                                                        net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                                .executes(PlotCommands::listFlags))))
                        .then(Commands.literal("info")
                                .then(flagArgument().executes(PlotCommands::flagInfo)))
                        .then(Commands.literal("get")
                                .then(flagArgument().executes(PlotCommands::flagGet)))
                        .then(Commands.literal("set")
                                .then(flagArgument()
                                        .then(Commands.argument("value", net.minecraft.commands.arguments.StringArgument.greedyString())
                                                .executes(PlotCommands::flagSet))))
                        .then(Commands.literal("add")
                                .then(flagArgument()
                                        .then(Commands.argument("value", net.minecraft.commands.arguments.StringArgument.greedyString())
                                                .executes(PlotCommands::flagSet))))
                        .then(Commands.literal("remove")
                                .then(flagArgument().executes(PlotCommands::flagRemove)))
                        .then(Commands.literal("clear").executes(PlotCommands::flagClear)))
                .then(Commands.literal("auto").executes(PlotCommands::auto))
                .then(Commands.literal("tick")
                        .executes(PlotCommands::tickInfo)
                        .then(Commands.literal("query").executes(PlotCommands::tickInfo))
                        .then(Commands.literal("rate")
                                .then(Commands.argument("rate", net.minecraft.commands.arguments.FloatArgument.floatArg(
                                                RegionTickControl.MIN_RATE,
                                                RegionTickControl.MAX_RATE))
                                        .executes(PlotCommands::tickRate)))
                        .then(Commands.literal("step")
                                .executes(context -> tickStep(context, 1))
                                .then(Commands.argument("time", TimeArgument.unboundedTime())
                                        .executes(context -> tickStep(context,
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "time")))))
                        .then(Commands.literal("sprint")
                                .then(Commands.literal("stop")
                                        .executes(PlotCommands::tickSprintStop))
                                .then(Commands.argument("time", TimeArgument.unboundedTime())
                                        .executes(PlotCommands::tickSprint)))
                        .then(Commands.literal("unfreeze")
                                .executes(context -> tickFreeze(context, false)))
                        .then(Commands.literal("freeze")
                                .executes(context -> tickFreeze(context, true))))
                .then(Commands.literal("world").executes(PlotCommands::world))
                .then(Commands.literal("setup").executes(PlotCommands::setup))
                .then(Commands.literal("merge")
                        .executes(context -> merge(context, "all"))
                        .then(Commands.argument("direction", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    for (String value : List.of("all", "north", "south",
                                            "east", "west")) {
                                        builder.suggest(value);
                                    }
                                    return builder.buildFuture();
                                }))
                                .executes(context -> merge(context,
                                        CommandSupport.lower(context, "direction")))))
                .then(Commands.literal("unmerge").executes(PlotCommands::unmerge))
                .then(Commands.literal("schematic")
                        .executes(PlotCommands::schematicList)
                        .then(Commands.literal("list").executes(PlotCommands::schematicList))
                        .then(Commands.literal("save")
                                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                        .executes(context -> schematicSave(context, "name", false))))
                        .then(Commands.literal("saveall")
                                .executes(context -> schematicSave(context, null, true)))
                        .then(Commands.literal("paste")
                                .executes(PlotCommands::schematicPaste)
                                .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                        .executes(PlotCommands::schematicPaste))))
                .then(Commands.literal("chat").executes(PlotCommands::chat))
                .then(Commands.literal("gamemode")
                        .executes(PlotCommands::gamemodeStatus)
                        .then(Commands.literal("status").executes(PlotCommands::gamemodeStatus))
                        .then(Commands.literal("bypass").executes(PlotCommands::gamemodeBypass)))
                .then(Commands.literal("help").executes(PlotCommands::help))
                .executes(PlotCommands::info);

        final CommandNode<CommandSourceStack> plotNode = dispatcher.register(root);
        final CommandNode<CommandSourceStack> infoNode = plotNode.getChild("info");
        // /p is the short form of /plot. The target root executes info when
        // used bare, while /p h and the other subcommand aliases still parse.
        final var pAlias = Commands.literal("p")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(plotNode);
        dispatcher.register(pAlias);
        for (String plotAlias : PLOT_ROOT_ALIASES) {
            dispatcher.register(Commands.literal(plotAlias)
                    .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel())))
                    .redirect(plotNode));
        }

        // PlotSquared subcommand aliases (from CommandDeclaration.aliases).
        addAlias(plotNode, "h", "home");
        addAlias(plotNode, "i", "info");
        for (String alias : List.of("l", "find", "search")) {
            addAlias(plotNode, alias, "list");
        }
        for (String alias : List.of("v", "tp", "teleport", "goto", "warp")) {
            addAlias(plotNode, alias, "visit");
        }
        addAlias(plotNode, "f", "flag");
        addAlias(plotNode, "t", "trust");
        addAlias(plotNode, "r", "remove");
        addAlias(plotNode, "ut", "untrust");
        addAlias(plotNode, "ud", "undeny");
        addAlias(plotNode, "pardon", "undeny");
        addAlias(plotNode, "d", "deny");
        addAlias(plotNode, "ban", "deny");
        for (String alias : List.of("owner", "so", "seto")) {
            addAlias(plotNode, alias, "setowner");
        }
        for (String alias : List.of("setalias", "sa", "name", "rename",
                "setname", "seta", "nameplot")) {
            addAlias(plotNode, alias, "alias");
        }
        addAlias(plotNode, "dispose", "delete");
        addAlias(plotNode, "del", "delete");
        addAlias(plotNode, "s", "set");
        addAlias(plotNode, "m", "merge");
        addAlias(plotNode, "schem", "schematic");
        addAlias(plotNode, "create", "setup");
        addAlias(plotNode, "u", "unmerge");
        addAlias(plotNode, "c", "chat");
        addAlias(plotNode, "gm", "gamemode");
        final CommandNode<CommandSourceStack> flagNode = plotNode.getChild("flag");
        final var flagsAlias = Commands.literal("flags")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(flagNode);
        dispatcher.register(flagsAlias);
        addAlias(flagNode, "s", "set");
        addAlias(flagNode, "a", "add");
        addAlias(flagNode, "r", "remove");
        addAlias(flagNode, "l", "list");
        addAlias(flagNode, "i", "info");
        addAlias(flagNode, "g", "get");
        addAlias(flagNode, "c", "clear");
    }

    private static void addAlias(CommandNode<CommandSourceStack> parent,
                                 String alias, String targetName) {
        final CommandNode<CommandSourceStack> target = parent.getChild(targetName);
        if (target == null) {
            return;
        }
        final var builder = Commands.literal(alias).redirect(target);
        if (target.getCommand() != null) {
            builder.executes(target.getCommand());
        }
        parent.addChild(builder.build());
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String>
    flagArgument() {
        return Commands.argument("flag", net.minecraft.commands.arguments.StringArgument.word())
                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                    for (String name : PlotFlagRegistry.suggestionNames()) {
                        builder.suggest(name);
                    }
                    return builder.buildFuture();
                }));
    }

    private static boolean ensureClaimLimit(ServerPlayer player) {
        final var settings = PlotWorld.settings();
        final int limit = PlotClaimLimits.limit(player);
        if (limit == Integer.MAX_VALUE) {
            return true;
        }
        final int owned = PlotClaimLimits.ownedCount(player);
        if (owned < limit) {
            return true;
        }
        final long remaining = PlotClaimLimits.remainingUnlockTicks(player);
        final StringBuilder message = new StringBuilder("Plot limit reached: ")
                .append(owned).append('/').append(limit);
        if (remaining > 0) {
            final long minutes = (remaining + 1199L) / 1200L;
            message.append("; full limit ").append(settings.plotLimit)
                    .append(" unlocks after ")
                    .append(settings.playtimeUnlockHours).append("h total playtime (")
                    .append(minutes / 60).append('h').append(minutes % 60).append("m remaining)");
        }
        Messages.send(player, Messages.error(message.toString()));
        return false;
    }

    private static int claim(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.PLOT + ".claim");
        final ServerPlayer player = CommandSupport.player(context);
        if (!ensureClaimLimit(player)) {
            return 0;
        }
        final PlotManager manager = PlotManager.get(CommandSupport.level(context));
        if (manager.at(player.blockPosition()).isPresent()) {
            Messages.send(player, Messages.error("You are already standing in a plot"));
            return 0;
        }
        final io.mikaple.crythst.api.world.RegionBounds bounds;
        if (PlotWorld.isPlotWorld(player.level())) {
            final PlotWorld.Cell cell = PlotWorld.cellAt(
                    player.blockPosition().getX(), player.blockPosition().getZ());
            if (cell.road()) {
                Messages.send(player, Messages.error(
                        "Stand inside a plot square (not on a road) or use /plot auto"));
                return 0;
            }
            bounds = PlotWorld.bounds(cell);
            if (manager.store().overlapping(bounds).isPresent()) {
                Messages.send(player, Messages.error("That plot is already claimed"));
                return 0;
            }
        } else {
            bounds = CommandSupport.selection(context).bounds();
        }
        try {
            final Plot plot = manager.claim(bounds, player.getUUID(),
                    player.getScoreboardName());
            PlotTickRegions.sync(player.level(), plot);
            if (PlotWorld.isPlotWorld(player.level())) {
                setPlotWall(player.level(), plot, true);
                PlotSignService.placeClaimSign(player.level(), plot);
            }
            Messages.send(player, Messages.success("Claimed plot " + plot.describe()));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error("Could not claim: " + error.getMessage()));
            return 0;
        }
    }

    private static int auto(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.PLOT + ".claim");
        final ServerPlayer player = CommandSupport.player(context);
        if (!ensureClaimLimit(player)) {
            return 0;
        }
        if (!PlotWorld.isPlotWorld(player.level())) {
            Messages.send(player, Messages.error(
                    "Use /plot world first; /plot auto only works in the plot world"));
            return 0;
        }
        final PlotManager manager = PlotManager.get(player.level());
        final int originX = Math.floorDiv(player.blockPosition().getX(),
                PlotWorld.cellSize(PlotWorld.settings()));
        final int originZ = Math.floorDiv(player.blockPosition().getZ(),
                PlotWorld.cellSize(PlotWorld.settings()));
        for (int radius = 0; radius <= 64; radius++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    final PlotWorld.Cell cell = new PlotWorld.Cell(originX + dx, originZ + dz,
                            false);
                    final var bounds = PlotWorld.bounds(cell);
                    if (manager.store().overlapping(bounds).isPresent()) {
                        continue;
                    }
                    final Plot plot = manager.claim(bounds, player.getUUID(),
                            player.getScoreboardName());
                    PlotTickRegions.sync(player.level(), plot);
                    setPlotWall(player.level(), plot, true);
                    PlotSignService.placeClaimSign(player.level(), plot);
                    teleportToPlot(player, plot);
                    Messages.send(player, Messages.success("Claimed " + plot.describe()));
                    return 1;
                }
            }
        }
        Messages.send(player, Messages.error("No free plot found nearby"));
        return 0;
    }

    private static int world(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel target = context.getSource().getServer().getLevel(PlotWorld.DIMENSION);
        if (target == null) {
            Messages.send(player, Messages.error(
                    "Plot dimension crythst_creative:plot is not loaded; check the datapack"));
            return 0;
        }
        final var settings = PlotWorld.settings();
        player.teleportTo(target, 0.5, settings.plotHeight + 2.0, 0.5,
                java.util.Set.of(), 0.0F, 0.0F, true);
        Messages.send(player, Messages.success("Teleported to the plot world"));
        return 1;
    }

    private static int setup(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                Plot world: crythst_creative:plot (type minecraft:overworld, generator crythst_creative:plots).
                It is shipped as a datapack dimension. Use /plot world to enter, then /plot auto or
                /plot claim inside a plot square. /plot setup no longer needs to create a world.
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int setComponent(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final String component = CommandSupport.lower(context, "component");
        if (component.equals("biome")) {
            final String biome = CreativeTokenArgument.getToken(context, "pattern");
            try {
                final int chunks = PlotTerrainService.setBiome(player.level(), plot, biome);
                Messages.send(player, Messages.success("Set biome to " + biome
                        + " in " + chunks + " chunk(s)"));
                return 1;
            } catch (IllegalArgumentException error) {
                Messages.send(player, Messages.error(error.getMessage()));
                return 0;
            }
        }
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        try {
            final EditEngine.Result result = PlotTerrainService.setComponent(
                    CommandSupport.session(context), player.level(), plot, component, pattern);
            Messages.send(player, Messages.success("Set " + component + ": " + result.summary()));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error(error.getMessage()));
            return 0;
        }
    }

    private static int merge(CommandContext<CommandSourceStack> context, String direction)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        try {
            final PlotMergeService.MergeResult result = PlotMergeService.merge(
                    player.level(), PlotManager.get(player.level()), plot, direction);
            Messages.send(player, Messages.success("Merged " + result.absorbedPlots()
                    + " plot(s) into " + result.plot().describe()
                    + " changed=" + result.changedBlocks()));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error(error.getMessage()));
            return 0;
        }
    }

    private static int unmerge(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        try {
            final PlotMergeService.UnmergeResult result = PlotMergeService.unmerge(
                    player.level(), PlotManager.get(player.level()), plot);
            Messages.send(player, Messages.success("Split into " + result.plots().size()
                    + " plots; changed=" + result.changedBlocks()));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error(error.getMessage()));
            return 0;
        }
    }

    // ------------------------------------------------------------------
    // Plot schematics
    // ------------------------------------------------------------------

    private static int schematicList(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final List<String> files = io.mikaple.crythst.creative.blueprint.BlueprintService
                .list(context.getSource().getServer());
        if (files.isEmpty()) {
            Messages.send(player, Messages.info("No plot schematics found"));
        } else {
            Messages.send(player, Messages.info("Plot schematics (" + files.size() + "): "
                    + String.join(", ", files)));
        }
        return files.size();
    }

    private static int schematicSave(CommandContext<CommandSourceStack> context, String nameArg,
                                     boolean all)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        if (!PlotWorld.isPlotWorld(player.level())) {
            Messages.send(player, Messages.error(
                    "Plot schematics can only be saved in the plot world"));
            return 0;
        }
        final List<Plot> plots;
        if (all) {
            plots = PlotManager.get(player.level()).store()
                    .ownedBy(player.getUUID(), player.getScoreboardName());
            if (plots.isEmpty()) {
                Messages.send(player, Messages.error("You do not own any plots"));
                return 0;
            }
        } else {
            plots = List.of(plotAt(player));
            if (!PlotPermissions.canBuild(player, plots.getFirst())) {
                throw NOT_TRUSTED.create();
            }
        }
        final String name = nameArg == null ? null
                : net.minecraft.commands.arguments.StringArgument.getString(context, nameArg);
        int saved = 0;
        for (Plot plot : plots) {
            final String plotName = all ? schematicName(plot) : name;
            try {
                final var path = io.mikaple.crythst.creative.blueprint.BlueprintService.save(
                        player.level(), plotSelection(plot), plotName,
                        io.mikaple.crythst.creative.blueprint.BlueprintService.Format.SPONGE,
                        player.getScoreboardName());
                Messages.send(player, Messages.success("Saved plot schematic to " + path));
                saved++;
            } catch (java.io.IOException | IllegalArgumentException error) {
                Messages.send(player, Messages.error("Could not save plot schematic: "
                        + error.getMessage()));
            }
        }
        return saved;
    }

    private static int schematicPaste(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final String name = context.getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("name"))
                ? net.minecraft.commands.arguments.StringArgument.getString(context, "name") : null;
        try {
            final Object blueprint = name == null
                    ? CommandSupport.session(context).blueprint()
                    : io.mikaple.crythst.creative.blueprint.BlueprintService
                            .loadObject(context.getSource().getServer(), name);
            if (blueprint == null) {
                Messages.send(player, Messages.error(
                        "No plot schematic loaded; use /plot schematic paste <name>"));
                return 0;
            }
            final var settings = PlotWorld.settings();
            final var target = new BlockPos(plot.bounds().west(), settings.plotHeight + 1,
                    plot.bounds().north());
            final EditEngine.Result result = io.mikaple.crythst.creative.blueprint
                    .BlueprintService.paste(CommandSupport.session(context), player.level(),
                            blueprint, target);
            Messages.send(player, Messages.success("Pasted "
                    + io.mikaple.crythst.creative.blueprint.BlueprintService.name(blueprint)
                    + ": " + result.summary()));
            return 1;
        } catch (java.io.IOException | IllegalArgumentException error) {
            Messages.send(player, Messages.error("Could not paste plot schematic: "
                    + error.getMessage()));
            return 0;
        }
    }

    private static String schematicName(Plot plot) {
        final String base = plot.alias() != null && !plot.alias().isBlank()
                ? plot.alias() : "plot_" + plot.id();
        return base.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    private static io.mikaple.crythst.creative.core.selection.Selection plotSelection(Plot plot) {
        final var settings = PlotWorld.settings();
        return io.mikaple.crythst.creative.core.selection.Selection.of(plot.dimension(),
                new BlockPos(plot.bounds().west(), settings.plotHeight + 1,
                        plot.bounds().north()),
                new BlockPos(plot.bounds().east(), Math.max(settings.plotHeight + 1,
                        settings.maxBuildHeight - 1), plot.bounds().south()));
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (plot.booleanFlag("notify.plot.info.hide")
                && !PlotFlagRules.member(plot, player)
                && !PlotPermissions.canBypass(player)) {
            Messages.send(player, Messages.info("Plot #" + plot.id() + " (details hidden)"));
            return 1;
        }
        Messages.send(player, Messages.info(plot.describe()));
        final String description = plot.flagValue("plot.meta.description");
        if (description != null && !description.isBlank()) {
            Messages.send(player, Component.literal(description).withStyle(ChatFormatting.GRAY));
        }
        Messages.send(player, Component.literal("trusted=" + plot.trusted().size()
                + " denied=" + plot.denied().size()
                + " flags=" + plot.flags().size()).withStyle(ChatFormatting.GRAY));
        if (!plot.flags().isEmpty()) {
            final StringBuilder builder = new StringBuilder();
            for (Map.Entry<String, String> entry : plot.flags().entrySet()) {
                if (!builder.isEmpty()) {
                    builder.append(", ");
                }
                builder.append(entry.getKey()).append('=').append(entry.getValue());
            }
            Messages.send(player, Component.literal(builder.toString())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final List<Plot> plots = PlotManager.get(player.level()).store().ownedBy(player.getUUID(), player.getScoreboardName());
        if (plots.isEmpty()) {
            Messages.send(player, Messages.info("You do not own any plots"));
            return 1;
        }
        for (Plot plot : plots) {
            Messages.send(player, Component.literal(plot.describe()).withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    /**
     * Handles bare {@code /p home}, {@code /p h}, {@code /plot home} and the
     * plot-root aliases before dimension gating and command parsing, so players
     * can return to their plot from any world.
     */
    public static boolean tryHandleHome(CommandSourceStack source, String raw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        final String[] parts = homeCommandParts(raw);
        if (parts == null) {
            return false;
        }
        final Integer index = homeIndex(parts);
        if (parts.length == 3 && index == null) {
            return false;
        }
        final Optional<Plot> plot = homePlot(player, index);
        if (plot.isEmpty()) {
            Messages.send(player, Messages.error(index == null
                    ? "You do not own a plot"
                    : "You do not own plot #" + index));
            return true;
        }
        teleportToPlot(player, plot.get());
        return true;
    }

    /** Pure syntax check for the home shortcut, exposed for unit tests. */
    static boolean isHomeCommand(String raw) {
        final String[] parts = homeCommandParts(raw);
        if (parts == null) {
            return false;
        }
        return parts.length == 2 || (parts.length == 3 && homeIndex(parts) != null);
    }

    private static String[] homeCommandParts(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.startsWith("/")) {
            value = value.substring(1).trim();
        }
        if (value.isEmpty()) {
            return null;
        }
        final String[] parts = value.split("\\s+");
        if (parts.length < 2 || parts.length > 3 || parts[0].indexOf(':') >= 0) {
            return null;
        }
        final String root = parts[0].toLowerCase(Locale.ROOT);
        final String sub = parts[1].toLowerCase(Locale.ROOT);
        if (!PLOT_ROOTS.contains(root) || (!sub.equals("home") && !sub.equals("h"))) {
            return null;
        }
        return parts;
    }

    private static Integer homeIndex(String[] parts) {
        if (parts.length != 3) {
            return null;
        }
        try {
            final int index = Integer.parseInt(parts[2]);
            return index >= 1 ? index : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Optional<Plot> homePlot(ServerPlayer player, Integer index) {
        if (index != null) {
            final List<Plot> owned = ownedPlots(player);
            if (index < 1 || index > owned.size()) {
                return Optional.empty();
            }
            return Optional.of(owned.get(index - 1));
        }
        final List<Plot> owned = ownedPlots(player);
        final Optional<Plot> here = PlotManager.get(player.level())
                .at(player.blockPosition());
        if (here.isPresent() && here.get().isOwner(player.getUUID(),
                player.getScoreboardName())) {
            return here;
        }
        return owned.stream().findFirst();
    }

    private static List<Plot> ownedPlots(ServerPlayer player) {
        final List<Plot> owned = new ArrayList<>();
        final ServerLevel current = player.level();
        final MinecraftServer server = current.getServer();
        if (server == null) {
            owned.addAll(firstOwned(current, player));
            return owned;
        }
        final ServerLevel plotLevel = server.getLevel(PlotWorld.DIMENSION);
        if (plotLevel != null) {
            owned.addAll(firstOwned(plotLevel, player));
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level == plotLevel) {
                continue;
            }
            owned.addAll(firstOwned(level, player));
        }
        return owned;
    }

    private static List<Plot> firstOwned(ServerLevel level, ServerPlayer player) {
        return PlotManager.get(level).store()
                .ownedBy(player.getUUID(), player.getScoreboardName());
    }

    private static int home(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = homePlot(player, null).orElseThrow(NO_PLOT::create);
        teleportToPlot(player, plot);
        return 1;
    }

    private static int homeNumber(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final int index = IntegerArgument.getInteger(context, "number");
        final Optional<Plot> plot = homePlot(player, index);
        if (plot.isEmpty()) {
            Messages.send(player, Messages.error("You do not own plot #" + index));
            return 0;
        }
        teleportToPlot(player, plot.get());
        return 1;
    }

    private static int visit(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = target(context, net.minecraft.commands.arguments.StringArgument.getString(context, "player"));
        final Plot plot = PlotManager.get(target.level()).store()
                .ownedBy(target.getUUID(), target.getScoreboardName()).stream().findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(
                        Component.literal("That player has no plot")).create());
        if (!plot.dimension().equals(player.level().dimension())) {
            Messages.send(player, Messages.error("That plot is in another dimension"));
            return 0;
        }
        teleportToPlot(player, plot);
        return 1;
    }

    private static int trust(CommandContext<CommandSourceStack> context, boolean add)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        final ServerPlayer target = target(context, net.minecraft.commands.arguments.StringArgument.getString(context, "player"));
        if (add) {
            plot.trust(target.getUUID(), target.getScoreboardName());
        } else {
            plot.untrust(target.getUUID(), target.getScoreboardName());
        }
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success((add ? "Trusted " : "Untrusted ")
                + target.getScoreboardName()));
        return 1;
    }

    private static int deny(CommandContext<CommandSourceStack> context, boolean add)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        final ServerPlayer target = target(context, net.minecraft.commands.arguments.StringArgument.getString(context, "player"));
        if (add) {
            plot.deny(target.getUUID(), target.getScoreboardName());
        } else {
            plot.undeny(target.getUUID(), target.getScoreboardName());
        }
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success((add ? "Denied " : "Undenied ")
                + target.getScoreboardName()));
        return 1;
    }

    private static int setOwner(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        final ServerPlayer target = target(context, net.minecraft.commands.arguments.StringArgument.getString(context, "player"));
        plot.setOwner(target.getUUID(), target.getScoreboardName());
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success("Plot owner is now "
                + target.getScoreboardName()));
        return 1;
    }

    private static int alias(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        plot.setAlias(net.minecraft.commands.arguments.StringArgument.getString(context, "name"));
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success("Plot alias: " + plot.alias()));
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> context, boolean confirm)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        if (!confirm) {
            Messages.send(player, Messages.warning("Run /plot delete confirm to delete "
                    + plot.describe()));
            return 0;
        }
        if (PlotWorld.isPlotWorld(player.level())) {
            setPlotWall(player.level(), plot, false);
        }
        final String regionName = PlotTickRegions.name(plot);
        PlotSubtickBreakpoints.unarm(player.level(), regionName);
        PlotSubtickBreakpoints.clear(player.level(), regionName);
        PlotTickRegions.remove(player.level(), plot);
        clearSubtickPresentation(player.level());
        PlotManager.get(player.level()).delete(plot.id());
        Messages.send(player, Messages.success("Deleted plot " + plot.id()));
        return 1;
    }

    private static int tickInfo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        final RegionTickControl control = runtime.tickControl(region.name());
        Messages.send(player, Component.literal("Plot " + plot.id() + " tick: "
                + region.tickSettings().autoTick()
                + " random=" + region.tickSettings().randomTicks()
                + " interval=" + region.tickSettings().intervalTicks()
                + " maxChunks=" + region.tickSettings().maxChunksPerTick()
                + " | " + control.describe()));
        return 1;
    }

    private static int tickRate(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        final float rate = net.minecraft.commands.arguments.FloatArgument.getFloat(context, "rate");
        runtime.tickControl(region.name()).rate(rate);
        runtime.put(region.withTickSettings(RegionTickControl.activeSettings(
                region.tickSettings())));
        Messages.send(player, Messages.success("Plot tick rate: " + rate));
        return 1;
    }

    private static int tickFreeze(CommandContext<CommandSourceStack> context, boolean freeze)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        if (freeze) {
            runtime.tickControl(region.name()).freeze();
        } else {
            // Unfreezing must fully tear down subtick: stop the live session
            // (including autostep/breakpoint rapid stepping), disarm breakpoint
            // mode for this plot, refresh clients to the inactive state, and
            // remove every server-side subtick display entity.
            PlotSubtickBreakpoints.unarm(player.level(), region.name());
            runtime.tickManager().stopSubtick(region);
            PlotSubtickBreakpoints.clear(player.level(), region.name());
            runtime.tickControl(region.name()).unfreeze();
            runtime.put(region.withTickSettings(RegionTickControl.activeSettings(
                    region.tickSettings())));
            clearSubtickPresentation(player.level());
            SubtickServerNetworking.broadcast(player.level());
            RegionTickSync.notifyChanged(player.level());
        }
        Messages.send(player, Messages.success("Plot tick " + (freeze ? "frozen" : "unfrozen")));
        return 1;
    }

    /**
     * Removes every subtick marker entity in a level, including any lingering
     * displays that are no longer tracked by the live snapshot.
     */
    private static void clearSubtickPresentation(ServerLevel level) {
        SubtickMarkerService.showLatest(level, List.of());
        RegionGlassMarkerService.clear(level);
        final List<Entity> staleMarkers = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (SubtickMarkerService.isMarker(entity)
                    || SubtickMarkerService.isLabel(entity)
                    || io.mikaple.crythst.integration.minecraft.RegionGlassMarker
                    .isMarker(entity)) {
                staleMarkers.add(entity);
            }
        }
        for (Entity entity : staleMarkers) {
            entity.discard();
        }
    }

    private static int tickStep(CommandContext<CommandSourceStack> context, int ticks)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        final RegionTickControl control = runtime.tickControl(region.name());
        if (!control.frozen()) {
            Messages.send(player, Messages.error("The plot tick region is not frozen"));
            return 0;
        }
        runtime.put(region.withTickSettings(RegionTickControl.activeSettings(
                region.tickSettings())));
        final var result = runtime.tickManager().stepRegionNow(region, ticks);
        Messages.send(player, Messages.success("Plot tick stepped " + ticks
                + " | " + result.summary()));
        return 1;
    }

    private static int tickSprint(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        final RegionTickControl control = runtime.tickControl(region.name());
        if (control.frozen()) {
            Messages.send(player, Messages.error("Unfreeze the plot tick region first"));
            return 0;
        }
        final int ticks = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "time");
        control.sprint(ticks);
        runtime.put(region.withTickSettings(RegionTickControl.activeSettings(
                region.tickSettings())));
        Messages.send(player, Messages.success("Plot tick sprinting for " + ticks));
        return 1;
    }

    private static int tickSprintStop(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Plot plot = tickPlot(context);
        final ServerPlayer player = CommandSupport.player(context);
        final WorldRuntime runtime = WorldRuntime.get(player.level());
        final WorldRegion region = PlotTickRegions.region(player.level(), plot).orElseThrow();
        runtime.tickControl(region.name()).stopSprint();
        Messages.send(player, Messages.success("Stopped plot tick sprint"));
        return 1;
    }

    private static Plot tickPlot(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        PlotTickRegions.sync(player.level(), plot);
        return plot;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final List<BlockPos> positions = new ArrayList<>();
        final var bounds = plot.bounds();
        final int minY;
        final int maxY;
        if (bounds.hasYRange()) {
            minY = bounds.minY();
            maxY = bounds.maxY();
        } else if (PlotWorld.isPlotWorld(player.level())) {
            // Plot columns are full height; keep the generated floor and clear above it.
            minY = PlotWorld.settings().plotHeight + 1;
            maxY = player.level().getMaxY();
        } else {
            minY = player.level().getMinY();
            maxY = player.level().getMaxY();
        }
        for (int y = minY; y <= maxY; y++) {
            for (int z = bounds.north(); z <= bounds.south(); z++) {
                for (int x = bounds.west(); x <= bounds.east(); x++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions,
                BlockPattern.of(Blocks.AIR.defaultBlockState()), null, 1_000_000, "plot clear");
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static final int FLAGS_PER_PAGE = 8;

    private static int listFlags(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        String filter = context.getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("category"))
                ? net.minecraft.commands.arguments.StringArgument.getString(context, "category").toLowerCase(Locale.ROOT)
                : null;
        int requestedPage = context.getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("page"))
                ? net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "page")
                : 1;
        // `/plot flag list 2` arrives as a word argument; treat all-digit
        // categories as a page so both syntaxes work.
        if (filter != null && !filter.isEmpty()
                && filter.chars().allMatch(Character::isDigit)) {
            requestedPage = Integer.parseInt(filter);
            filter = null;
        }

        final List<Map.Entry<String, List<PlotFlag>>> categories = new ArrayList<>();
        for (Map.Entry<String, List<PlotFlag>> category : PlotFlagRegistry.byCategory().entrySet()) {
            if (filter != null && !category.getKey().startsWith(filter)) {
                continue;
            }
            if (!category.getValue().isEmpty()) {
                categories.add(category);
            }
        }
        final List<PlotFlag> flags = new ArrayList<>();
        for (Map.Entry<String, List<PlotFlag>> category : categories) {
            flags.addAll(category.getValue());
        }
        final int pages = Math.max(1, (flags.size() + FLAGS_PER_PAGE - 1) / FLAGS_PER_PAGE);
        final int page = Math.min(requestedPage, pages);
        final int from = (page - 1) * FLAGS_PER_PAGE;
        final int to = Math.min(flags.size(), from + FLAGS_PER_PAGE);

        Messages.send(player, Component.translatableWithFallback(
                "crythst_creative.plot.flag.list.header",
                "Plot flags (%s/%s)", page, pages).withStyle(ChatFormatting.AQUA));
        String lastCategory = null;
        for (int i = from; i < to; i++) {
            final PlotFlag flag = flags.get(i);
            if (!flag.category().equals(lastCategory)) {
                lastCategory = flag.category();
                Messages.send(player, Component.literal("  ")
                        .append(Component.translatableWithFallback(
                                PlotFlag.categoryKey(flag.category()), flag.category()))
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
            final Component description = Component.translatableWithFallback(
                    flag.descriptionKey(), flag.description());
            Messages.send(player, Component.literal("    ")
                    .append(Component.translatableWithFallback(flag.nameKey(), flag.id())
                            .withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" = " + flag.defaultValue())
                            .withStyle(ChatFormatting.GRAY))
                    .withStyle(style -> style.withHoverEvent(
                            new HoverEvent.ShowText(description))));
        }
        if (page < pages) {
            Messages.send(player, Component.translatableWithFallback(
                    "crythst_creative.plot.flag.list.next",
                    "Next page: /plot flag list%s %s",
                    filter == null ? "" : " " + filter, page + 1)
                    .withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int flagInfo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        Messages.send(player, Component.translatableWithFallback(flag.nameKey(), flag.id())
                .withStyle(ChatFormatting.AQUA));
        Messages.send(player, Component.translatableWithFallback(
                flag.descriptionKey(), flag.description()).withStyle(ChatFormatting.GRAY));
        Messages.send(player, Component.literal("type=" + flag.type()
                + " default=" + flag.defaultValue()
                + " allowed=" + flag.allowedValues()).withStyle(ChatFormatting.DARK_GRAY));
        if (!flag.aliases().isEmpty()) {
            Messages.send(player, Component.literal("old names: "
                    + String.join(", ", flag.aliases())).withStyle(ChatFormatting.DARK_GRAY));
        }
        final Plot plot = plotAt(player);
        Messages.send(player, Component.literal("this plot: " + plot.flagValue(flag.id()))
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int flagGet(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        Messages.send(player, Messages.info(flag.id() + " = " + plot.flagValue(flag.id())
                + (plot.flags().containsKey(flag.id()) ? " (override)" : " (default)")
                + (PlotFlagPolicy.adminOnly(flag.id()) ? " (admin only)" : "")));
        return 1;
    }

    private static int flagSet(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "flag");
        final String value = net.minecraft.commands.arguments.StringArgument.getString(context, "value");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        requireFlagAdmin(player, flag);
        try {
            plot.setFlag(flag.id(), value);
            PlotManager.get(player.level()).changed();
            Messages.send(player, Messages.success(flag.id() + " = "
                    + plot.flagValue(flag.id()) + " (old name: " + name + ")"));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error(error.getMessage()));
            return 0;
        }
    }

    private static int flagRemove(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!PlotPermissions.canBuild(player, plot)) {
            throw NOT_TRUSTED.create();
        }
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        requireFlagAdmin(player, flag);
        if (plot.removeFlag(flag.id())) {
            PlotManager.get(player.level()).changed();
            Messages.send(player, Messages.success("Removed override " + flag.id()));
        } else {
            Messages.send(player, Messages.info(flag.id() + " already uses the default"));
        }
        return 1;
    }

    private static int flagClear(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        requireOwner(player, plot);
        final boolean admin = flagAdmin(player);
        for (String flagId : List.copyOf(plot.flags().keySet())) {
            if (!admin && PlotFlagPolicy.adminOnly(flagId)) {
                continue;
            }
            plot.removeFlag(flagId);
        }
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success(admin
                ? "Cleared all plot flag overrides"
                : "Cleared plot flag overrides (admin-only flags kept)"));
        return 1;
    }

    private static void requireFlagAdmin(ServerPlayer player, PlotFlag flag)
            throws CommandSyntaxException {
        if (PlotFlagPolicy.adminOnly(flag.id()) && !flagAdmin(player)) {
            throw ADMIN_FLAG.create();
        }
    }

    private static boolean flagAdmin(ServerPlayer player) {
        return PlotPermissions.canBypass(player)
                || CreativePermissions.allowed(player, CreativePermissions.PLOT_FLAG_ADMIN);
    }

    private static int gamemodeStatus(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("Plot game mode bypass: "
                + (PlotPlayerRuntime.gamemodeBypass(player) ? "enabled" : "disabled")));
        return 1;
    }

    private static int gamemodeBypass(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean enabled = PlotPlayerRuntime.toggleGamemodeBypass(player);
        Messages.send(player, enabled
                ? Messages.success("Plot game mode bypass enabled; plot gamemode flags will not lock you")
                : Messages.info("Plot game mode bypass disabled"));
        return 1;
    }

    private static int chat(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean enabled = PlotPlayerRuntime.toggleChat(player);
        Messages.send(player, enabled
                ? Messages.success("Plot chat enabled; messages go to plot members")
                : Messages.info("Plot chat disabled"));
        return 1;
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /plot claim | info | list | home | visit <player>
                /plot add|remove|trust|untrust <player>
                /plot deny|undeny <player> | setowner <player> | alias <name>
                /plot delete confirm | clear
                /plot flag list [category] | info <flag> | get <flag>
                /plot flag set|add <flag> <value> | remove <flag> | clear
                Flags use clear canonical names; old PlotSquared names are aliases.
                /plot set floor|wall|road|all|air|main|middle|outline|border <pattern>
                /plot set biome <biome>
                /plot world | auto | setup
                /plot merge [all|north|south|east|west] | unmerge
                /plot schematic list|save <name>|saveall|paste [name]
                /plot chat | gamemode status|bypass
                /plot tick query|rate|step|sprint|freeze|unfreeze
                /subtick step [count] | autostep | autostop | autodelay [seconds]
                /fly [on|off|status]
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static void setPlotWall(ServerLevel level, Plot plot, boolean claimed) {
        final var settings = PlotWorld.settings();
        final var state = PlotWorld.blockState(claimed
                ? settings.claimedWallBlock : settings.wallBlock);
        final java.util.List<BlockChange> changes = new java.util.ArrayList<>();
        for (BlockPos pos : PlotWorld.wallTopPositions(plot.bounds(), settings)) {
            changes.add(BlockChange.of(pos, state));
        }
        if (!changes.isEmpty()) {
            PlotInfrastructureGuard.bypass(() -> new WorldEditor(level,
                    io.mikaple.crythst.api.world.WorldEditOptions.defaults()).apply(changes));
        }
    }

    private static Plot plotAt(ServerPlayer player) throws CommandSyntaxException {
        return PlotManager.get(player.level()).at(player.blockPosition())
                .orElseThrow(NO_PLOT::create);
    }

    private static void requireOwner(ServerPlayer player, Plot plot)
            throws CommandSyntaxException {
        if (!PlotPermissions.canBypass(player) && !plot.isOwner(player.getUUID(), player.getScoreboardName())) {
            throw NOT_OWNER.create();
        }
    }

    private static ServerPlayer target(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        final ServerPlayer target = context.getSource().getServer().getPlayerList()
                .getPlayerByName(name);
        if (target == null) {
            throw UNKNOWN_PLAYER.create(name);
        }
        return target;
    }

    private static boolean teleportToPlot(ServerPlayer player, Plot plot) {
        final MinecraftServer server = player.level().getServer();
        final ServerLevel level = server == null ? null : server.getLevel(plot.dimension());
        if (level == null) {
            Messages.send(player, Messages.error("That plot's world is not loaded"));
            return false;
        }
        final BlockPos center = plot.center();
        final int y = Math.max(center.getY(),
                level.getHeight(Heightmap.Types.MOTION_BLOCKING, center.getX(), center.getZ()) + 1);
        if (!player.teleportTo(level, center.getX() + 0.5, y, center.getZ() + 0.5,
                java.util.Set.of(), player.getYRot(), player.getXRot(), false)) {
            Messages.send(player, Messages.error("Could not teleport to " + plot.describe()));
            return false;
        }
        Messages.send(player, Messages.success("Teleported to " + plot.describe()));
        return true;
    }
}
