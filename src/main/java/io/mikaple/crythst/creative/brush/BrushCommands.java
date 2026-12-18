package io.mikaple.crythst.creative.brush;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Brush commands shared by WorldEdit, GoBrush and VoxelSniper. */
public final class BrushCommands {
    private BrushCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("brush")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .then(Commands.literal("off").executes(context -> {
                    final CreativeSession session = CommandSupport.session(context);
                    session.setBrush(CreativeSession.BrushSettings.DEFAULT);
                    session.setBrushItem(null);
                    Messages.send(CommandSupport.player(context),
                            Messages.success("Brush cleared"));
                    return 1;
                }))
                .then(Commands.literal("info").executes(BrushCommands::info))
                .then(Commands.literal("pattern")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::pattern))
                                .executes(BrushCommands::setPattern)))
                .then(Commands.literal("size")
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.5))
                                .executes(context -> setRadius(context,
                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "radius")))))
                .then(Commands.literal("height")
                        .then(Commands.argument("height", net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.5))
                                .executes(context -> setHeight(context,
                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "height")))))
                .then(Commands.literal("mask")
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::mask))
                                .executes(context -> setMask(context, false))))
                .then(Commands.literal("gmask")
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::mask))
                                .executes(context -> setMask(context, true))))
                .then(Commands.literal("help").executes(BrushCommands::help))
                .then(Commands.argument("type", net.minecraft.commands.arguments.StringArgument.word())
                        .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                            for (String name : BrushRegistry.names()) {
                                builder.suggest(name);
                            }
                            return builder.buildFuture();
                        }))
                        .executes(BrushCommands::select)
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions.serverOnly(CommandSuggestions::pattern))
                                .executes(context -> bind(context, 3.0, 1.0))
                                .then(Commands.argument("radius", net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.5))
                                        .executes(context -> bind(context,
                                                net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "radius"),
                                                1.0))
                                        .then(Commands.argument("height",
                                                        net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.5))
                                                .executes(context -> bind(context,
                                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "radius"),
                                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "height")))))));

        final CommandNode<CommandSourceStack> brushNode = dispatcher.register(root);
        final CommandNode<CommandSourceStack> creative = dispatcher.getRoot().getChild("creative");
        if (creative != null) {
            // Attach the same brush tree under /creative without duplicating code.
            // Brigadier nodes can only have one parent, so use a redirect.
            dispatcher.register(Commands.literal("creative")
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.BRUSH)
                            && CreativeDimensions.isEnabled(source.getLevel())))
                    .then(Commands.literal("brush").redirect(brushNode)));
        }
        dispatcher.register(Commands.literal("b")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(brushNode));
        dispatcher.register(Commands.literal("/brush")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(brushNode));
        dispatcher.register(Commands.literal("//brush")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(brushNode));
        dispatcher.register(Commands.literal("/mask")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("mask")));
        dispatcher.register(Commands.literal("//mask")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("mask")));
        dispatcher.register(Commands.literal("/gmask")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("gmask")));
        dispatcher.register(Commands.literal("//gmask")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("gmask")));
        dispatcher.register(Commands.literal("/pattern")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("pattern")));
        dispatcher.register(Commands.literal("//pattern")
                .requires(CommandSupport.requirement(source -> CreativeDimensions.isEnabled(source.getLevel()))).redirect(
                brushNode.getChild("pattern")));
    }

    private static int select(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final String typeName = net.minecraft.commands.arguments.StringArgument.getString(context, "type");
        final CreativeSession session = CommandSupport.session(context);
        final ServerPlayer player = CommandSupport.player(context);
        try {
            final double radius = Double.parseDouble(typeName);
            final CreativeSession.BrushSettings old = session.brush();
            session.setBrush(new CreativeSession.BrushSettings(old.brushType(), radius,
                    old.height(), old.size(), old.pattern(), old.mask(), old.performer()));
            Messages.send(player, Messages.success("Brush radius: " + radius));
            return 1;
        } catch (NumberFormatException ignored) {
            // Not a size; select a brush type below.
        }
        final Brush brush = BrushRegistry.find(typeName)
                .orElseThrow(() -> new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                        Component.literal("Unknown brush: " + typeName)).create());
        final CreativeSession.BrushSettings old = session.brush();
        final String patternText = old.pattern() == null ? "minecraft:stone" : old.pattern();
        BlockPattern.parse(patternText, CommandSupport.blocks(context));
        session.setBrush(new CreativeSession.BrushSettings(brush.id(), old.radius(),
                old.height(), old.size(), patternText, old.mask(), old.performer()));
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            held = new ItemStack(Items.BLAZE_ROD);
            player.getInventory().add(held);
        }
        session.setBrushItem(held.getItem());
        Messages.send(player, Messages.success("Brush " + brush.id()
                + " pattern=" + patternText + " radius=" + old.radius()
                + " bound to " + held.getItemName().getString()));
        return 1;
    }

    private static int bind(CommandContext<CommandSourceStack> context, double radius, double height)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final String typeName = net.minecraft.commands.arguments.StringArgument.getString(context, "type");
        final Brush brush = BrushRegistry.find(typeName)
                .orElseThrow(() -> new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                        Component.literal("Unknown brush: " + typeName)).create());
        final String patternText = CreativeTokenArgument.getToken(context, "pattern");
        BlockPattern.parse(patternText, CommandSupport.blocks(context));
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(brush.id(), radius, height,
                old.size(), patternText, old.mask(), old.performer()));
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            held = new ItemStack(Items.BLAZE_ROD);
            player.getInventory().add(held);
        }
        session.setBrushItem(held.getItem());
        Messages.send(player, Messages.success("Brush " + brush.id()
                + " pattern=" + patternText + " radius=" + radius
                + " height=" + height
                + " bound to " + held.getItemName().getString()));
        return 1;
    }

    private static int setPattern(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final String patternText = CreativeTokenArgument.getToken(context, "pattern");
        BlockPattern.parse(patternText, CommandSupport.blocks(context));
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                old.height(), old.size(), patternText, old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Brush pattern: " + patternText));
        return 1;
    }

    private static int setRadius(CommandContext<CommandSourceStack> context, double radius)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), radius,
                old.height(), old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Brush radius: " + radius));
        return 1;
    }

    private static int setHeight(CommandContext<CommandSourceStack> context, double height)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings old = session.brush();
        session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                height, old.size(), old.pattern(), old.mask(), old.performer()));
        Messages.send(CommandSupport.player(context),
                Messages.success("Brush height: " + height));
        return 1;
    }

    private static int setMask(CommandContext<CommandSourceStack> context, boolean global)
            throws CommandSyntaxException {
        final String text = CreativeTokenArgument.getToken(context, "mask");
        BlockMask.parse(text, CommandSupport.blocks(context));
        final CreativeSession session = CommandSupport.session(context);
        if (global) {
            session.setPrimaryMask(text);
        } else {
            final CreativeSession.BrushSettings old = session.brush();
            session.setBrush(new CreativeSession.BrushSettings(old.brushType(), old.radius(),
                    old.height(), old.size(), old.pattern(), text, old.performer()));
        }
        Messages.send(CommandSupport.player(context),
                Messages.success((global ? "Global mask: " : "Brush mask: ") + text));
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final CreativeSession.BrushSettings brush = session.brush();
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("Brush type: " + brush.brushType()
                + " pattern=" + brush.pattern()
                + " radius=" + brush.radius()
                + " height=" + brush.height()
                + " mask=" + session.primaryMask()));
        return 1;
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /brush <type> <pattern> [radius] [height]
                /brush off | info | pattern <pattern> | size <radius> | height <height>
                /brush mask <mask> | gmask <mask>
                Types: sphere, hsphere, cylinder, hcylinder, cube, hcube, single, cone
                Aliases: //brush, //mask, //gmask, /gb, /gobrush, /b
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }
}
