package io.mikaple.crythst.creative.blueprint;

import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.api.blueprint.Blueprint;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.suggestions.SuggestionContext;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** {@code //schem} commands; loading uses Crythst's multi-format reader. */
public final class BlueprintCommands {
    private BlueprintCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("schem")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.WORLD_EDIT)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(BlueprintCommands::list)
                .then(Commands.literal("list").executes(BlueprintCommands::list))
                .then(Commands.literal("formats").executes(BlueprintCommands::formats))
                .then(Commands.literal("clear").executes(BlueprintCommands::clear))
                .then(Commands.literal("info")
                        .then(Commands.argument("file", net.minecraft.commands.arguments.StringArgument.string())
                                .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(BlueprintCommands::suggest))
                                .executes(BlueprintCommands::info)))
                .then(Commands.literal("load")
                        .then(Commands.argument("file", net.minecraft.commands.arguments.StringArgument.string())
                                .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(BlueprintCommands::suggest))
                                .executes(BlueprintCommands::load)))
                .then(Commands.literal("paste")
                        .executes(context -> paste(context, null, null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> paste(context, null, "pos"))))
                .then(Commands.literal("place")
                        .then(Commands.argument("file", net.minecraft.commands.arguments.StringArgument.string())
                                .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(BlueprintCommands::suggest))
                                .executes(context -> paste(context, "file", null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(context -> paste(context, "file", "pos")))))
                .then(Commands.literal("save")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> save(context, null))
                                .then(Commands.argument("format", net.minecraft.commands.arguments.StringArgument.word())
                                        .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                            for (String value : List.of("sponge", "vanilla", "axiom")) {
                                                builder.suggest(value);
                                            }
                                            return builder.buildFuture();
                                        }))
                                        .executes(context -> save(context, "format")))));

        final CommandNode<CommandSourceStack> registered = dispatcher.register(root);
        // Brigadier's register returns the freshly built node even when a
        // same-named node already exists and the new children were merged into
        // it. Redirects must target the attached node or 26.4.1's suggestion
        // tree rejects them as a hidden subtree.
        final CommandNode<CommandSourceStack> attached = dispatcher.getRoot().getChild("schem");
        final CommandNode<CommandSourceStack> node = attached != null ? attached : registered;
        final var schematic = Commands.literal("/schematic")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.WORLD_EDIT)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(node);
        if (node.getCommand() != null) {
            schematic.executes(node.getCommand());
        }
        dispatcher.register(schematic);
        final var schematics = Commands.literal("/schematics")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.WORLD_EDIT)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(node);
        if (node.getCommand() != null) {
            schematics.executes(node.getCommand());
        }
        dispatcher.register(schematics);
        final var blueprintAlias = Commands.literal("/cblueprint")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.WORLD_EDIT)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .redirect(node);
        if (node.getCommand() != null) {
            blueprintAlias.executes(node.getCommand());
        }
        dispatcher.register(blueprintAlias);
        final CommandNode<CommandSourceStack> creative = dispatcher.getRoot().getChild("creative");
        if (creative != null) {
            dispatcher.register(Commands.literal("creative")
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.WORLD_EDIT)
                            && CreativeDimensions.isEnabled(source.getLevel())))
                    .then(Commands.literal("schem").redirect(node)));
        }
    }

    private static int list(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final List<String> files = BlueprintService.list(context.getSource().getServer());
        final ServerPlayer player = CommandSupport.player(context);
        if (files.isEmpty()) {
            Messages.send(player, Messages.info("No blueprints found"));
        } else {
            Messages.send(player, Messages.info("Blueprints (" + files.size() + "): "
                    + String.join(", ", files)));
        }
        return files.size();
    }

    private static int formats(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        Messages.send(CommandSupport.player(context), Messages.info(
                "Read: Sponge v1/v2/v3, MCEdit, Litematica, Axiom .bp, vanilla structure, Crythst volume"
                        + " | Write: Sponge v3 (.schem), vanilla (.nbt), Axiom (.bp)"));
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.session(context).setBlueprint(null);
        Messages.send(CommandSupport.player(context), Messages.success("Blueprint clipboard cleared"));
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Blueprint blueprint = read(context, "file");
        Messages.send(CommandSupport.player(context), Messages.info(describe(blueprint)));
        return blueprint.isEmpty() ? 0 : 1;
    }

    private static int load(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Blueprint blueprint = read(context, "file");
        final CreativeSession session = CommandSupport.session(context);
        session.setBlueprint(blueprint);
        Messages.send(CommandSupport.player(context),
                Messages.success("Loaded " + describe(blueprint)));
        return blueprint.isEmpty() ? 0 : 1;
    }

    private static int paste(CommandContext<CommandSourceStack> context, String fileArg,
                             String posArg) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Blueprint blueprint;
        if (fileArg == null) {
            blueprint = (Blueprint) CommandSupport.session(context).blueprint();
            if (blueprint == null) {
                throw new SimpleCommandExceptionType(Component.literal(
                        "No blueprint loaded; use //schem load <file>")).create();
            }
        } else {
            blueprint = read(context, fileArg);
        }
        final BlockPos target = posArg == null ? player.blockPosition()
                : BlockPosArgument.getBlockPos(context, posArg);
        final EditEngine.Result result = BlueprintService.paste(
                CommandSupport.session(context), CommandSupport.level(context), blueprint, target);
        Messages.send(player, Messages.success("Pasted " + blueprint.name() + " at "
                + target.toShortString() + "; " + result.summary()));
        return 1;
    }

    private static int save(CommandContext<CommandSourceStack> context, String formatArg)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final String name = net.minecraft.commands.arguments.StringArgument.getString(context, "name");
        final String formatToken = formatArg == null ? null
                : net.minecraft.commands.arguments.StringArgument.getString(context, formatArg);
        try {
            final Path path = BlueprintService.save(player.level(), selection, name,
                    BlueprintService.Format.parse(formatToken), player.getScoreboardName());
            Messages.send(player, Messages.success("Saved blueprint to " + path));
            return 1;
        } catch (IOException | IllegalArgumentException error) {
            Messages.send(player, Messages.error("Could not save blueprint: "
                    + error.getMessage()));
            return 0;
        }
    }

    private static Blueprint read(CommandContext<CommandSourceStack> context, String arg)
            throws CommandSyntaxException {
        try {
            return BlueprintService.load(context.getSource().getServer(),
                    net.minecraft.commands.arguments.StringArgument.getString(context, arg));
        } catch (IOException | RuntimeException error) {
            throw new SimpleCommandExceptionType(Component.literal(
                    "Blueprint read failed: " + error.getMessage())).create();
        }
    }

    private static java.util.concurrent.CompletableFuture<
            com.mojang.brigadier.suggestion.Suggestions> suggest(
            MinecraftServer server,
            CommandContext<? extends SuggestionContext> context,
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        return SuggestionContext.suggest(BlueprintService.list(server), builder);
    }

    private static String describe(Blueprint blueprint) {
        return "Blueprint " + blueprint.name()
                + " | format=" + blueprint.format().displayName()
                + " | size=" + blueprint.sizeX() + "x" + blueprint.sizeY() + "x"
                + blueprint.sizeZ()
                + " | blocks=" + blueprint.blockCount()
                + " | palette=" + blueprint.paletteSize()
                + " | blockEntities=" + blueprint.blockEntities().size()
                + " | warnings=" + blueprint.warnings().size();
    }
}
