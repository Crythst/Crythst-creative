package io.mikaple.crythst.creative.arceon;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.selection.Selection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Optional;

/** Core Arceon tool subset. */
public final class ArceonCommands {
    private static final List<String> COLORS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green",
            "red", "black");
    private static final SimpleCommandExceptionType BAD_COLOR = new SimpleCommandExceptionType(
            Component.literal("Unknown color"));
    private static final SimpleCommandExceptionType NO_BLOCK = new SimpleCommandExceptionType(
            Component.literal("Unknown block"));

    private ArceonCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var arceon = Commands.literal("arceon")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ARCEON))
                .executes(ArceonCommands::help);
        final var registered = dispatcher.register(arceon);
        dispatcher.register(Commands.literal("arc").redirect(registered));

        registerTool(dispatcher, "colorreplace", "colorreplace");
        registerTool(dispatcher, "typereplace", "typereplace");
        registerTool(dispatcher, "wax", "wax");
        registerTool(dispatcher, "fixconnect", "fixconnect");
        registerTool(dispatcher, "smear", "smear");
        registerTool(dispatcher, "roof", "roof");
        registerTool(dispatcher, "spike", "spike");
        registerTool(dispatcher, "dashes", "dashes");
        registerTool(dispatcher, "wiki", "wiki");
        registerTool(dispatcher, "suggest", "suggest");

        final var brush = dispatcher.getRoot().getChild("brush");
        if (brush != null) {
            for (String alias : List.of("arcbrush", "//ab", "//arcbrush")) {
                final var node = Commands.literal(alias).redirect(brush);
                if (brush.getCommand() != null) {
                    node.executes(brush.getCommand());
                }
                dispatcher.register(node);
            }
        }
    }

    private static void registerTool(CommandDispatcher<CommandSourceStack> dispatcher,
                                     String name, String tool) {
        final var root = Commands.literal("//" + name)
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ARCEON)
                        && CreativeDimensions.isEnabled(source.getLevel()));
        switch (tool) {
            case "colorreplace", "typereplace" -> root.then(Commands.argument("from",
                            StringArgumentType.word())
                    .then(Commands.argument("to", StringArgumentType.word())
                            .executes(context -> replace(context, tool))));
            case "wax", "fixconnect", "wiki", "suggest" ->
                    root.executes(context -> simple(context, tool));
            case "smear" -> root.then(Commands.argument("amount",
                            IntegerArgumentType.integer())
                    .executes(context -> smear(context, null))
                    .then(Commands.argument("direction", StringArgumentType.word())
                            .executes(context -> smear(context,
                                    StringArgumentType.getString(context, "direction")))));
            default -> {
            }
        }
        dispatcher.register(root);
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                Arceon tools:
                //colorreplace <from> <to> [selection]
                //typereplace <from> <to> [selection]
                //wax | //fixconnect
                //smear <amount> [north|south|east|west|up|down]
                //roof <pattern> <width> [height]
                //spike <pattern> <size1> <size2>
                //dashes <pattern> <dash> <gap>
                //arcbrush / //ab  -> brush tool
                //wiki | //suggest
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int simple(CommandContext<CommandSourceStack> context, String tool)
            throws CommandSyntaxException {
        return switch (tool) {
            case "wiki" -> {
                send(context, "Arceon reference: https://arceon.gitbook.io/arceon-wiki");
                yield 1;
            }
            case "suggest" -> {
                send(context, "Suggestions: https://app.feedbacky.net/b/Arceon");
                yield 1;
            }
            case "wax" -> wax(context);
            case "fixconnect" -> fixConnect(context);
            default -> 0;
        };
    }

    private static int replace(CommandContext<CommandSourceStack> context, String tool)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = player.level();
        final String from = StringArgumentType.getString(context, "from").toLowerCase(Locale.ROOT);
        final String to = StringArgumentType.getString(context, "to").toLowerCase(Locale.ROOT);
        if (tool.equals("colorreplace") && (!COLORS.contains(from) || !COLORS.contains(to))) {
            throw BAD_COLOR.create();
        }
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    final Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    final String path = id.getPath();
                    final String targetPath;
                    if (tool.equals("colorreplace")) {
                        if (!path.startsWith(from + "_")) {
                            continue;
                        }
                        targetPath = to + path.substring(from.length());
                    } else {
                        if (!path.contains(from)) {
                            continue;
                        }
                        targetPath = to;
                    }
                    final Block block = BuiltInRegistries.BLOCK.getOptional(
                            Identifier.fromNamespaceAndPath(id.getNamespace(), targetPath))
                            .orElse(null);
                    if (block == null) {
                        continue;
                    }
                    final BlockState target = applyProperties(state, block.defaultBlockState());
                    if (!target.equals(state)) {
                        changes.add(new BlockChange(pos, target, null, state));
                    }
                }
            }
        }
        return apply(context, player, level, changes, visited, tool);
    }

    private static int wax(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = player.level().getBlockState(pos);
                    visited++;
                    final Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    if (!id.getPath().contains("copper") || id.getPath().startsWith("waxed_")) {
                        continue;
                    }
                    final String targetPath = "waxed_" + id.getPath();
                    final Block block = BuiltInRegistries.BLOCK.getOptional(
                            Identifier.fromNamespaceAndPath(id.getNamespace(), targetPath))
                            .orElse(null);
                    if (block != null) {
                        changes.add(new BlockChange(pos,
                                applyProperties(state, block.defaultBlockState()), null, state));
                    }
                }
            }
        }
        return apply(context, player, player.level(), changes, visited, "wax");
    }

    private static int fixConnect(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = player.level().getBlockState(pos);
                    if (!state.isAir()) {
                        player.level().getChunkSource().blockChanged(pos);
                    }
                }
            }
        }
        send(context, "Refreshed block connections in " + selection.describe());
        return 1;
    }

    private static int smear(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        final Direction direction = directionName == null
                ? player.getDirection() : parseDirection(directionName);
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = player.level().getBlockState(pos);
                    visited++;
                    if (state.isAir()) {
                        continue;
                    }
                    final BlockPos target = pos.relative(direction, amount);
                    if (!selection.contains(target)) {
                        continue;
                    }
                    final BlockState current = player.level().getBlockState(target);
                    if (current.isAir()) {
                        changes.add(new BlockChange(target, state, null, current));
                    }
                }
            }
        }
        return apply(context, player, player.level(), changes, visited, "smear");
    }

    private static int roof(CommandContext<CommandSourceStack> context, Integer heightArg)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final int width = IntegerArgumentType.getInteger(context, "width");
        final int height = heightArg == null ? Math.max(1, width / 2) : heightArg;
        final Set<BlockPos> positions = new LinkedHashSet<>();
        final int centerZ = (selection.minZ() + selection.maxZ()) / 2;
        for (int x = selection.minX(); x <= selection.maxX(); x++) {
            for (int d = 0; d <= width; d++) {
                final int rise = Math.max(0, (width - d) * height / Math.max(1, width));
                positions.add(new BlockPos(x, selection.maxY() + 1 + rise, centerZ + d));
                positions.add(new BlockPos(x, selection.maxY() + 1 + rise, centerZ - d));
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon roof");
        send(context, result.summary());
        return 1;
    }

    private static int spike(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final int size1 = IntegerArgumentType.getInteger(context, "size1");
        final int size2 = IntegerArgumentType.getInteger(context, "size2");
        final Set<BlockPos> positions = new LinkedHashSet<>();
        final int centerX = (selection.minX() + selection.maxX()) / 2;
        final int centerZ = (selection.minZ() + selection.maxZ()) / 2;
        final int minY = selection.minY();
        final int maxY = selection.maxY();
        for (int y = minY; y <= maxY; y++) {
            final double t = (double) (y - minY) / Math.max(1, maxY - minY);
            final double radius = size1 + (size2 - size1) * t;
            final int r = Math.max(1, (int) Math.round(radius));
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (dx * dx + dz * dz <= r * r) {
                        positions.add(new BlockPos(centerX + dx, y, centerZ + dz));
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon spike");
        send(context, result.summary());
        return 1;
    }

    private static int dashes(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final int dash = IntegerArgumentType.getInteger(context, "dash");
        final int gap = IntegerArgumentType.getInteger(context, "gap");
        final Set<BlockPos> positions = new LinkedHashSet<>();
        final int y = (selection.minY() + selection.maxY()) / 2;
        final boolean alongX = selection.sizeX() >= selection.sizeZ();
        final int length = alongX ? selection.sizeX() : selection.sizeZ();
        for (int i = 0; i < length; i++) {
            if (i % Math.max(1, dash + gap) >= dash) {
                continue;
            }
            if (alongX) {
                positions.add(new BlockPos(selection.minX() + i, y,
                        (selection.minZ() + selection.maxZ()) / 2));
            } else {
                positions.add(new BlockPos((selection.minX() + selection.maxX()) / 2, y,
                        selection.minZ() + i));
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon dashes");
        send(context, result.summary());
        return 1;
    }

    private static int apply(CommandContext<CommandSourceStack> context, ServerPlayer player,
                             ServerLevel level, List<BlockChange> changes, long visited,
                             String description) throws CommandSyntaxException {
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), level, changes, visited, 0, false,
                "arceon " + description);
        send(context, result.summary());
        return 1;
    }

    private static Direction parseDirection(String value) throws CommandSyntaxException {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "north" -> Direction.NORTH;
            case "south" -> Direction.SOUTH;
            case "east" -> Direction.EAST;
            case "west" -> Direction.WEST;
            case "up" -> Direction.UP;
            case "down" -> Direction.DOWN;
            default -> throw new SimpleCommandExceptionType(
                    Component.literal("Unknown direction: " + value)).create();
        };
    }

    private static BlockState applyProperties(BlockState source, BlockState target) {
        BlockState result = target;
        for (Property<?> property : source.getProperties()) {
            result = copyProperty(source, result, property);
        }
        return result;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState copyProperty(BlockState source, BlockState target,
                                           Property property) {
        if (target.hasProperty(property)) {
            return target.setValue(property, (Comparable) source.getValue(property));
        }
        return target;
    }

    private static void send(CommandContext<CommandSourceStack> context, String message) {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, Messages.success(message));
        } else {
            context.getSource().sendSuccess(() -> Component.literal(message), false);
        }
    }
}
