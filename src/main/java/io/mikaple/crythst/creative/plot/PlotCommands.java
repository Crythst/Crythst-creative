package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.plot.flag.PlotFlag;
import io.mikaple.crythst.creative.plot.flag.PlotFlagRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * <p>Clearly absent by design: {@code /plot auto}, {@code /plot setup},
 * {@code /plot merge}/{@code unmerge} and anything that would need a plot
 * chunk generator. Those wait for Crythst's world-generation API. Claiming,
 * membership, flags, info, visit, home and clear operate on ordinary world
 * regions.</p>
 */
public final class PlotCommands {
    private static final SimpleCommandExceptionType NO_PLOT =
            new SimpleCommandExceptionType(Component.literal("No plot at your position"));
    private static final SimpleCommandExceptionType NOT_OWNER =
            new SimpleCommandExceptionType(Component.literal("Only the plot owner can do that"));
    private static final SimpleCommandExceptionType NOT_TRUSTED =
            new SimpleCommandExceptionType(Component.literal("You are not trusted on this plot"));
    private static final DynamicCommandExceptionType UNKNOWN_FLAG =
            new DynamicCommandExceptionType(name -> Component.literal("Unknown plot flag: " + name));
    private static final DynamicCommandExceptionType UNKNOWN_PLAYER =
            new DynamicCommandExceptionType(name -> Component.literal("Player not online: " + name));
    private static final SimpleCommandExceptionType NO_WORLDGEN =
            new SimpleCommandExceptionType(Component.literal(
                    "Plot world generation is disabled: waiting for Crythst's world-generation API"));

    private PlotCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("plot")
                .then(Commands.literal("claim").executes(PlotCommands::claim))
                .then(Commands.literal("info").executes(PlotCommands::info))
                .then(Commands.literal("list").executes(PlotCommands::list))
                .then(Commands.literal("home").executes(PlotCommands::home))
                .then(Commands.literal("visit")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(PlotCommands::visit)))
                .then(Commands.literal("add")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> trust(context, true))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> trust(context, false))))
                .then(Commands.literal("trust")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> trust(context, true))))
                .then(Commands.literal("untrust")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> trust(context, false))))
                .then(Commands.literal("deny")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> deny(context, true))))
                .then(Commands.literal("undeny")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> deny(context, false))))
                .then(Commands.literal("setowner")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(PlotCommands::setOwner)))
                .then(Commands.literal("alias")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(PlotCommands::alias)))
                .then(Commands.literal("delete")
                        .executes(context -> delete(context, false))
                        .then(Commands.literal("confirm")
                                .executes(context -> delete(context, true))))
                .then(Commands.literal("clear").executes(PlotCommands::clear))
                .then(Commands.literal("flag").executes(PlotCommands::listFlags)
                        .then(Commands.literal("list").executes(PlotCommands::listFlags)
                                .then(Commands.argument("category", StringArgumentType.word())
                                        .executes(PlotCommands::listFlags)))
                        .then(Commands.literal("info")
                                .then(flagArgument().executes(PlotCommands::flagInfo)))
                        .then(Commands.literal("get")
                                .then(flagArgument().executes(PlotCommands::flagGet)))
                        .then(Commands.literal("set")
                                .then(flagArgument()
                                        .then(Commands.argument("value", StringArgumentType.greedyString())
                                                .executes(PlotCommands::flagSet))))
                        .then(Commands.literal("add")
                                .then(flagArgument()
                                        .then(Commands.argument("value", StringArgumentType.greedyString())
                                                .executes(PlotCommands::flagSet))))
                        .then(Commands.literal("remove")
                                .then(flagArgument().executes(PlotCommands::flagRemove)))
                        .then(Commands.literal("clear").executes(PlotCommands::flagClear)))
                .then(Commands.literal("auto").executes(PlotCommands::notImplemented))
                .then(Commands.literal("setup").executes(PlotCommands::notImplemented))
                .then(Commands.literal("merge").executes(PlotCommands::notImplemented))
                .then(Commands.literal("unmerge").executes(PlotCommands::notImplemented))
                .then(Commands.literal("help").executes(PlotCommands::help));

        final CommandNode<CommandSourceStack> plotNode = dispatcher.register(root);
        dispatcher.register(Commands.literal("p")
                .requires(source -> CreativePermissions.allowed(source, CreativePermissions.PLOT))
                .redirect(plotNode.getChild("info")));
        dispatcher.register(Commands.literal("plots")
                .requires(source -> CreativePermissions.allowed(source, CreativePermissions.PLOT))
                .redirect(plotNode));
        dispatcher.register(Commands.literal("flags")
                .requires(source -> CreativePermissions.allowed(source, CreativePermissions.PLOT))
                .redirect(plotNode.getChild("flag")));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String>
    flagArgument() {
        return Commands.argument("flag", StringArgumentType.word())
                .suggests((context, builder) -> {
                    for (String name : PlotFlagRegistry.suggestionNames()) {
                        builder.suggest(name);
                    }
                    return builder.buildFuture();
                });
    }

    private static int claim(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.PLOT + ".claim");
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final PlotManager manager = PlotManager.get(CommandSupport.level(context));
        if (manager.at(player.blockPosition()).isPresent()) {
            Messages.send(player, Messages.error("You are already standing in a plot"));
            return 0;
        }
        try {
            final Plot plot = manager.claim(selection.bounds(), player.getUUID(),
                    player.getScoreboardName());
            Messages.send(player, Messages.success("Claimed plot " + plot.describe()));
            return 1;
        } catch (IllegalArgumentException error) {
            Messages.send(player, Messages.error("Could not claim: " + error.getMessage()));
            return 0;
        }
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        Messages.send(player, Messages.info(plot.describe()));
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
        final List<Plot> plots = PlotManager.get(player.level()).store().ownedBy(player.getUUID());
        if (plots.isEmpty()) {
            Messages.send(player, Messages.info("You do not own any plots"));
            return 1;
        }
        for (Plot plot : plots) {
            Messages.send(player, Component.literal(plot.describe()).withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int home(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final PlotManager manager = PlotManager.get(player.level());
        final Optional<Plot> here = manager.at(player.blockPosition());
        final Plot plot = here.or(() -> manager.store().ownedBy(player.getUUID()).stream()
                        .findFirst())
                .orElseThrow(NO_PLOT::create);
        teleportToPlot(player, plot);
        return 1;
    }

    private static int visit(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = target(context, StringArgumentType.getString(context, "player"));
        final Plot plot = PlotManager.get(target.level()).store()
                .ownedBy(target.getUUID()).stream().findFirst()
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
        final ServerPlayer target = target(context, StringArgumentType.getString(context, "player"));
        if (add) {
            plot.trust(target.getUUID());
        } else {
            plot.untrust(target.getUUID());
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
        final ServerPlayer target = target(context, StringArgumentType.getString(context, "player"));
        if (add) {
            plot.deny(target.getUUID());
        } else {
            plot.undeny(target.getUUID());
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
        final ServerPlayer target = target(context, StringArgumentType.getString(context, "player"));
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
        plot.setAlias(StringArgumentType.getString(context, "name"));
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
        PlotManager.get(player.level()).delete(plot.id());
        Messages.send(player, Messages.success("Deleted plot " + plot.id()));
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!plot.canBuild(player.getUUID())) {
            throw NOT_TRUSTED.create();
        }
        final List<BlockPos> positions = new ArrayList<>();
        final var bounds = plot.bounds();
        for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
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

    private static int listFlags(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String filter = context.getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("category"))
                ? StringArgumentType.getString(context, "category").toLowerCase(Locale.ROOT)
                : null;
        for (Map.Entry<String, List<PlotFlag>> category : PlotFlagRegistry.byCategory().entrySet()) {
            if (filter != null && !category.getKey().startsWith(filter)) {
                continue;
            }
            Messages.send(player, Component.literal("[" + category.getKey() + "]")
                    .withStyle(ChatFormatting.AQUA));
            for (PlotFlag flag : category.getValue()) {
                Messages.send(player, Component.literal("  " + flag.id() + " = "
                        + flag.defaultValue()).withStyle(ChatFormatting.GRAY));
            }
        }
        return 1;
    }

    private static int flagInfo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String name = StringArgumentType.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        Messages.send(player, Component.literal(flag.id()).withStyle(ChatFormatting.AQUA));
        Messages.send(player, Component.literal(flag.description())
                .withStyle(ChatFormatting.GRAY));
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
        final String name = StringArgumentType.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
        Messages.send(player, Messages.info(flag.id() + " = " + plot.flagValue(flag.id())
                + (plot.flags().containsKey(flag.id()) ? " (override)" : " (default)")));
        return 1;
    }

    private static int flagSet(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Plot plot = plotAt(player);
        if (!plot.canBuild(player.getUUID())) {
            throw NOT_TRUSTED.create();
        }
        final String name = StringArgumentType.getString(context, "flag");
        final String value = StringArgumentType.getString(context, "value");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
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
        if (!plot.canBuild(player.getUUID())) {
            throw NOT_TRUSTED.create();
        }
        final String name = StringArgumentType.getString(context, "flag");
        final PlotFlag flag = PlotFlagRegistry.resolve(name).orElseThrow(
                () -> UNKNOWN_FLAG.create(name));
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
        plot.clearFlags();
        PlotManager.get(player.level()).changed();
        Messages.send(player, Messages.success("Cleared all plot flag overrides"));
        return 1;
    }

    private static int notImplemented(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        throw NO_WORLDGEN.create();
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
                /plot auto, setup, merge and unmerge need world generation and are disabled.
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

    private static Plot plotAt(ServerPlayer player) throws CommandSyntaxException {
        return PlotManager.get(player.level()).at(player.blockPosition())
                .orElseThrow(NO_PLOT::create);
    }

    private static void requireOwner(ServerPlayer player, Plot plot)
            throws CommandSyntaxException {
        if (!plot.isOwner(player.getUUID())) {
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

    private static void teleportToPlot(ServerPlayer player, Plot plot) {
        final BlockPos center = plot.center();
        final ServerLevel level = player.level();
        final int y = Math.max(center.getY(),
                level.getHeight(Heightmap.Types.MOTION_BLOCKING, center.getX(), center.getZ()) + 1);
        player.teleportTo(center.getX() + 0.5, y, center.getZ() + 0.5);
        Messages.send(player, Messages.success("Teleported to " + plot.describe()));
    }
}
