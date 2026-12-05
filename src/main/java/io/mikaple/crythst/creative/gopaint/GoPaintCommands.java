package io.mikaple.crythst.creative.gopaint;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** goPaint-compatible command surface using the shared brush settings. */
public final class GoPaintCommands {
    private GoPaintCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var root = Commands.literal("gopaint")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.GOPAINT)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(GoPaintCommands::info)
                .then(Commands.literal("info").executes(GoPaintCommands::info))
                .then(Commands.literal("surface")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(GoPaintCommands::surface)))
                .then(Commands.literal("brush")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (String name : BrushRegistry.names()) {
                                        builder.suggest(name);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(GoPaintCommands::brush)))
                .then(Commands.literal("size")
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(0.5))
                                .executes(GoPaintCommands::size)))
                .then(Commands.literal("pattern")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions::pattern)
                                .executes(GoPaintCommands::pattern)))
                .then(Commands.literal("mask")
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions::mask)
                                .executes(GoPaintCommands::mask)));
        final var node = dispatcher.register(root);
        for (String alias : List.of("gp", "paint", "//gp", "//gopaint")) {
            final var aliasNode = Commands.literal(alias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.GOPAINT))
                    .redirect(node);
            if (node.getCommand() != null) {
                aliasNode.executes(node.getCommand());
            }
            dispatcher.register(aliasNode);
        }
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings brush = session.brush();
        Messages.send(CommandSupport.player(context), Component.literal(
                "goPaint surface=" + "#surface".equals(session.primaryMask())
                        + " brush=" + brush.brushType()
                        + " radius=" + brush.radius()
                        + " pattern=" + brush.pattern()));
        return 1;
    }

    private static int mask(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String text = CreativeTokenArgument.getToken(context, "mask");
        io.mikaple.crythst.creative.core.mask.BlockMask.parse(text,
                CommandSupport.blocks(context));
        CommandSupport.session(context).setPrimaryMask(text);
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint mask: " + text));
        return 1;
    }

    private static int surface(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final boolean enabled = BoolArgumentType.getBool(context, "enabled");
        CommandSupport.session(context).setPrimaryMask(enabled ? "#surface" : null);
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint surface mode: " + enabled));
        return 1;
    }

    private static int brush(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String name = StringArgumentType.getString(context, "name");
        final String id = BrushRegistry.find(name).map(brush -> brush.id()).orElse(null);
        if (id == null) {
            Messages.send(CommandSupport.player(context),
                    Messages.error("Unknown brush: " + name));
            return 0;
        }
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(id, old.radius(), old.height(),
                old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint brush: " + id));
        return 1;
    }

    private static int size(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final double radius = DoubleArgumentType.getDouble(context, "radius");
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), radius,
                old.height(), old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint radius: " + radius));
        return 1;
    }

    private static int pattern(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String text = CreativeTokenArgument.getToken(context, "pattern");
        BlockPattern.parse(text, CommandSupport.blocks(context));
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), text, old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("goPaint pattern: " + text));
        return 1;
    }
}
