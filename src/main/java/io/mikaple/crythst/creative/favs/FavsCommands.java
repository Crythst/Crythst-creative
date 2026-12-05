package io.mikaple.crythst.creative.favs;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * FastAsyncVoxelSniper command surface backed by the shared brush/history
 * core: {@code /v}, {@code /vr}, {@code /vh}, {@code /vc}, {@code /vl},
 * {@code /performer}, {@code /d}, {@code /u}, {@code /vs}.
 *
 * <p>Sniper brushes themselves are selected with {@code /b <short name>} and
 * resolve through {@link BrushRegistry} aliases such as {@code b}, {@code d},
 * {@code v}, {@code over}, {@code under}, {@code e}.</p>
 */
public final class FavsCommands {
    private FavsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerCommand(dispatcher, "v", FavsCommands::setPattern, CommandSuggestions::pattern,
                "voxel", "vi", "voxelink");
        registerCommand(dispatcher, "vr", FavsCommands::setReplaceMask, CommandSuggestions::mask,
                "voxelreplace", "vir", "voxelinkreplace");
        registerCommand(dispatcher, "vh", FavsCommands::setHeight, null, "voxelheight");
        registerCommand(dispatcher, "vc", FavsCommands::setCenter, null, "voxelcenter");
        registerCommand(dispatcher, "vl", FavsCommands::setList, CommandSuggestions::mask,
                "voxellist");
        registerCommand(dispatcher, "performer", FavsCommands::setPerformer, null, "perf");
        dispatcher.register(Commands.literal("d")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(FavsCommands::reset));
        dispatcher.register(Commands.literal("u")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(context -> undo(context, 1))
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 100))
                        .executes(context -> undo(context,
                                IntegerArgumentType.getInteger(context, "count")))));
        final var vsNode = dispatcher.register(Commands.literal("vs")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(FavsCommands::info)
                .then(Commands.literal("info").executes(FavsCommands::info))
                .then(Commands.literal("brushes").executes(FavsCommands::brushes))
                .then(Commands.literal("perf").executes(FavsCommands::info)));
        for (String voxelAlias : java.util.List.of("voxelsniper", "voxel")) {
            final var alias = Commands.literal(voxelAlias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.BRUSH)
                            && CreativeDimensions.isEnabled(source.getLevel()))
                    .redirect(vsNode);
            if (vsNode.getCommand() != null) {
                alias.executes(vsNode.getCommand());
            }
            dispatcher.register(alias);
        }
        dispatcher.register(Commands.literal("favs")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(FavsCommands::info));
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher,
                                        String name, CommandBody body,
                                        com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> suggestions,
                                        String... aliases) {
        final var value = Commands.argument("value", StringArgumentType.greedyString());
        if (suggestions != null) {
            value.suggests(suggestions);
        }
        value.executes(context -> body.run(context,
                StringArgumentType.getString(context, "value")));
        final LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(name)
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .then(value);
        final var node = dispatcher.register(builder);
        for (String alias : aliases) {
            dispatcher.register(Commands.literal(alias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.BRUSH)
                            && CreativeDimensions.isEnabled(source.getLevel()))
                    .redirect(node));
        }
    }

    private static int setPattern(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        BlockPattern.parse(value, CommandSupport.blocks(context));
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), value, old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Voxel pattern: " + value));
        return 1;
    }

    private static int setReplaceMask(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        final String normalized = value.equalsIgnoreCase("clear") || value.equalsIgnoreCase("none")
                ? null : value;
        if (normalized != null) {
            BlockMask.parse(normalized, CommandSupport.blocks(context));
        }
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), old.pattern(), normalized, old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Voxel replace mask: " + (normalized == null ? "none" : normalized)));
        return 1;
    }

    private static int setHeight(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        final double height;
        try {
            height = Double.parseDouble(value.trim());
        } catch (NumberFormatException error) {
            throw new SimpleCommandExceptionType(Component.literal(
                    "Expected a number: " + value)).create();
        }
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                height, old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Brush height: " + height));
        return 1;
    }

    private static int setCenter(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        final int center;
        try {
            center = Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw new SimpleCommandExceptionType(Component.literal(
                    "Expected an integer: " + value)).create();
        }
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), center, old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Brush center offset: " + center));
        return 1;
    }

    private static int setList(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        if (value.equalsIgnoreCase("clear")) {
            session.setVoxelList(null);
            Messages.send(CommandSupport.player(context), Messages.success("Voxel list cleared"));
            return 1;
        }
        BlockMask.parse(value, CommandSupport.blocks(context));
        session.setVoxelList(value);
        Messages.send(CommandSupport.player(context),
                Messages.success("Voxel list: " + value));
        return 1;
    }

    private static int setPerformer(CommandContext<CommandSourceStack> context, String value)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), old.pattern(), old.mask(), value.trim()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Performer: " + value
                        + " (material/replace semantics use /v and /vr)"));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setBrush(CreativeSession.BrushSettings.DEFAULT);
        session.setBrushItem(null);
        Messages.send(CommandSupport.player(context), Messages.success("Voxel toolkit reset"));
        return 1;
    }

    private static int undo(CommandContext<CommandSourceStack> context, int count)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        int undone = 0;
        for (int i = 0; i < count; i++) {
            final var entry = session.popUndo();
            if (entry == null) {
                break;
            }
            if (!entry.dimension().equals(player.level().dimension())) {
                session.pushUndo(entry);
                break;
            }
            EditEngine.undo(session, player.level(), entry);
            session.pushRedo(entry);
            undone++;
        }
        Messages.send(player, Messages.success("Undid " + undone + " edit(s)"));
        return undone;
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings brush = session.brush();
        Messages.send(CommandSupport.player(context), Messages.info("FAVS brush="
                + brush.brushType()
                + " pattern=" + brush.pattern()
                + " replace=" + brush.mask()
                + " height=" + brush.height()
                + " center=" + brush.size()
                + " performer=" + brush.performer()));
        return 1;
    }

    private static int brushes(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("Brushes: "
                + String.join(", ", BrushRegistry.names()));
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    @FunctionalInterface
    private interface CommandBody {
        int run(CommandContext<CommandSourceStack> context, String value)
                throws CommandSyntaxException;
    }
}
