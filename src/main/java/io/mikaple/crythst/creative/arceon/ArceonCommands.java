package io.mikaple.crythst.creative.arceon;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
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
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Core Arceon tool subset. */
public final class ArceonCommands {
    private static final List<String> COLORS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green",
            "red", "black");
    private static final SimpleCommandExceptionType BAD_COLOR = new SimpleCommandExceptionType(
            Component.literal("Unknown color"));
    private static final SimpleCommandExceptionType BAD_NUMBER = new SimpleCommandExceptionType(
            Component.literal("Expected a positive number"));
    private static final SimpleCommandExceptionType TOO_LARGE = new SimpleCommandExceptionType(
            Component.literal("The operation is too large"));
    private static final int MAX_RESIZE_VOLUME = 2_000_000;
    private static final Map<Character, String> FONT = new HashMap<>();

    static {
        font('A', "010|101|111|101|101");
        font('B', "110|101|110|101|110");
        font('C', "011|100|100|100|011");
        font('D', "110|101|101|101|110");
        font('E', "111|100|110|100|111");
        font('F', "111|100|110|100|100");
        font('G', "011|100|101|101|011");
        font('H', "101|101|111|101|101");
        font('I', "111|010|010|010|111");
        font('J', "001|001|001|101|010");
        font('K', "101|101|110|101|101");
        font('L', "100|100|100|100|111");
        font('M', "101|111|111|101|101");
        font('N', "101|111|111|111|101");
        font('O', "010|101|101|101|010");
        font('P', "110|101|110|100|100");
        font('Q', "010|101|101|110|011");
        font('R', "110|101|110|101|101");
        font('S', "011|100|010|001|110");
        font('T', "111|010|010|010|010");
        font('U', "101|101|101|101|111");
        font('V', "101|101|101|101|010");
        font('W', "101|101|111|111|101");
        font('X', "101|101|010|101|101");
        font('Y', "101|101|010|010|010");
        font('Z', "111|001|010|100|111");
        font('0', "111|101|101|101|111");
        font('1', "010|110|010|010|111");
        font('2', "110|001|010|100|111");
        font('3', "110|001|010|001|110");
        font('4', "101|101|111|001|001");
        font('5', "111|100|110|001|110");
        font('6', "011|100|110|101|010");
        font('7', "111|001|010|010|010");
        font('8', "010|101|010|101|010");
        font('9', "010|101|011|001|110");
        font(' ', "000|000|000|000|000");
        font('-', "000|000|111|000|000");
        font('.', "000|000|000|000|010");
        font('!', "010|010|010|000|010");
        font('?', "110|001|010|000|010");
        font('/', "001|001|010|100|100");
        font(',', "000|000|000|000|010");
        font(':', "000|010|000|010|000");
    }

    private ArceonCommands() {
    }

    private static void font(char character, String rows) {
        FONT.put(character, rows);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var arceon = Commands.literal("arceon")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ARCEON)))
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
        registerExtendedTools(dispatcher);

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
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ARCEON)
                        && CreativeDimensions.isEnabled(source.getLevel())));
        switch (tool) {
            case "colorreplace", "typereplace" -> root.then(Commands.argument("from",
                            net.minecraft.commands.arguments.StringArgument.word())
                    .then(Commands.argument("to", net.minecraft.commands.arguments.StringArgument.word())
                            .executes(context -> replace(context, tool))));
            case "wax", "fixconnect", "wiki", "suggest" ->
                    root.executes(context -> simple(context, tool));
            case "smear" -> root.then(Commands.argument("amount",
                            net.minecraft.commands.arguments.IntegerArgument.integer())
                    .executes(context -> smear(context, null))
                    .then(Commands.argument("direction", net.minecraft.commands.arguments.StringArgument.word())
                            .executes(context -> smear(context,
                                    net.minecraft.commands.arguments.StringArgument.getString(context, "direction")))));
            default -> {
            }
        }
        dispatcher.register(root);
    }

    private static void registerExtendedTools(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(arceon("arch")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .then(Commands.argument("height", net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                .executes(context -> arch(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "height"))))
                        .executes(context -> arch(context, -1))));
        dispatcher.register(arceon("resize")
                .then(Commands.argument("scale", net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.01))
                        .executes(context -> resize(context,
                                net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "scale")))));
        dispatcher.register(arceon("shadow")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .executes(ArceonCommands::shadow)));
        dispatcher.register(arceon("rope")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .then(Commands.argument("sag", net.minecraft.commands.arguments.IntegerArgument.integer(0))
                                .executes(context -> rope(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "sag"))))
                        .executes(context -> rope(context, -1))));
        dispatcher.register(arceon("river")
                .then(Commands.argument("width", net.minecraft.commands.arguments.IntegerArgument.integer(1))
                        .then(Commands.argument("depth", net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                .executes(context -> river(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "width"),
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "depth"))))
                        .executes(context -> river(context,
                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "width"), 3)))
                .executes(context -> river(context, 5, 3)));
        dispatcher.register(arceon("revolve")
                .then(Commands.argument("angle", net.minecraft.commands.arguments.DoubleArgument.doubleArg())
                        .then(Commands.argument("steps", net.minecraft.commands.arguments.IntegerArgument.integer(2))
                                .executes(context -> revolve(context,
                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "angle"),
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "steps"))))
                        .executes(context -> revolve(context,
                                net.minecraft.commands.arguments.DoubleArgument.getDouble(context, "angle"), 4)))
                .executes(context -> revolve(context, 360.0, 4)));
        dispatcher.register(arceon("text")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .then(Commands.argument("text", net.minecraft.commands.arguments.StringArgument.greedyString())
                                .executes(ArceonCommands::text))));
        dispatcher.register(arceon("font")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .then(Commands.argument("text", net.minecraft.commands.arguments.StringArgument.greedyString())
                                .executes(ArceonCommands::text))));
        dispatcher.register(arceon("smoothsnow").executes(ArceonCommands::smoothSnow));
        dispatcher.register(arceon("ss").executes(ArceonCommands::smoothSnow));
        dispatcher.register(arceon("road")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .then(Commands.argument("width", net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                .executes(context -> road(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "width"))))
                        .executes(context -> road(context, 3))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> arceon(
            String name) {
        return Commands.literal("//" + name)
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.ARCEON)
                        && CreativeDimensions.isEnabled(source.getLevel())));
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
                //arch <pattern> [height]
                //resize <scale>
                //shadow <pattern>
                //rope <pattern> [sag]
                //river [width] [depth]
                //revolve [angle] [steps]
                //text <pattern> <text>  |  //font <pattern> <text>
                //smoothsnow | //ss
                //road <pattern> [width]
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
        final String from = net.minecraft.commands.arguments.StringArgument.getString(context, "from").toLowerCase(Locale.ROOT);
        final String to = net.minecraft.commands.arguments.StringArgument.getString(context, "to").toLowerCase(Locale.ROOT);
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
        final int amount = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "amount");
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
        final int width = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "width");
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
        final int size1 = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "size1");
        final int size2 = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "size2");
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
        final int dash = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "dash");
        final int gap = net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "gap");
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

    private static int arch(CommandContext<CommandSourceStack> context, int heightArg)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final boolean alongX = selection.sizeX() >= selection.sizeZ();
        final int span = alongX ? selection.sizeX() : selection.sizeZ();
        final int height = heightArg > 0 ? heightArg
                : Math.max(3, Math.min(span / 2, Math.max(3, selection.sizeY())));
        final int baseY = selection.minY();
        final int centerCross = alongX
                ? (selection.minZ() + selection.maxZ()) / 2
                : (selection.minX() + selection.maxX()) / 2;
        final Set<BlockPos> positions = new LinkedHashSet<>();
        final int steps = Math.max(1, span - 1);
        for (int i = 0; i <= steps; i++) {
            final double t = steps == 0 ? 0.0 : (double) i / steps;
            final int rise = (int) Math.round(height * Math.sin(Math.PI * t));
            if (alongX) {
                positions.add(new BlockPos(selection.minX() + i, baseY + rise, centerCross));
            } else {
                positions.add(new BlockPos(centerCross, baseY + rise, selection.minZ() + i));
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon arch");
        send(context, result.summary());
        return 1;
    }

    private static int resize(CommandContext<CommandSourceStack> context, double scale)
            throws CommandSyntaxException {
        if (!(scale > 0.0) || !Double.isFinite(scale)) {
            throw BAD_NUMBER.create();
        }
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final int newX = Math.max(1, (int) Math.round(selection.sizeX() * scale));
        final int newY = Math.max(1, (int) Math.round(selection.sizeY() * scale));
        final int newZ = Math.max(1, (int) Math.round(selection.sizeZ() * scale));
        if ((long) newX * newY * newZ > MAX_RESIZE_VOLUME) {
            throw TOO_LARGE.create();
        }
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        states.put(pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        final double centerX = (selection.minX() + selection.maxX()) / 2.0 + 0.5;
        final double centerY = (selection.minY() + selection.maxY()) / 2.0 + 0.5;
        final double centerZ = (selection.minZ() + selection.maxZ()) / 2.0 + 0.5;
        final double newMinX = centerX - newX / 2.0;
        final double newMinY = centerY - newY / 2.0;
        final double newMinZ = centerZ - newZ / 2.0;
        for (int dy = 0; dy < newY; dy++) {
            final int sy = selection.minY() + (int) Math.floor(dy / scale);
            for (int dz = 0; dz < newZ; dz++) {
                final int sz = selection.minZ() + (int) Math.floor(dz / scale);
                for (int dx = 0; dx < newX; dx++) {
                    final int sx = selection.minX() + (int) Math.floor(dx / scale);
                    if (sx < selection.minX() || sx > selection.maxX()
                            || sy < selection.minY() || sy > selection.maxY()
                            || sz < selection.minZ() || sz > selection.maxZ()) {
                        continue;
                    }
                    final BlockState source = level.getBlockState(new BlockPos(sx, sy, sz));
                    if (source.isAir()) {
                        continue;
                    }
                    final BlockPos target = new BlockPos(
                            (int) Math.round(newMinX + dx),
                            (int) Math.round(newMinY + dy),
                            (int) Math.round(newMinZ + dz));
                    states.put(target, source);
                }
            }
        }
        return applyStates(context, level, states, "arceon resize");
    }

    private static int shadow(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        final int bottom = level.getMinY();
        for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
            for (int x = selection.minX(); x <= selection.maxX(); x++) {
                boolean present = false;
                for (int y = selection.minY(); y <= selection.maxY(); y++) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        present = true;
                        break;
                    }
                }
                if (!present) {
                    continue;
                }
                int surface = selection.minY() - 1;
                while (surface >= bottom
                        && level.getBlockState(new BlockPos(x, surface, z)).isAir()) {
                    surface--;
                }
                if (surface < bottom) {
                    continue;
                }
                final BlockPos target = new BlockPos(x, surface + 1, z);
                if (level.getBlockState(target).isAir()) {
                    states.put(target, pattern.next(level.getRandom()));
                }
            }
        }
        return applyStates(context, level, states, "arceon shadow");
    }

    private static int rope(CommandContext<CommandSourceStack> context, int sagArg)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final boolean alongX = selection.sizeX() >= selection.sizeZ();
        final int span = alongX ? selection.sizeX() : selection.sizeZ();
        final int sag = sagArg >= 0 ? sagArg : Math.max(1, span / 8);
        final int cross = alongX
                ? (selection.minZ() + selection.maxZ()) / 2
                : (selection.minX() + selection.maxX()) / 2;
        final Set<BlockPos> positions = new LinkedHashSet<>();
        final int steps = Math.max(1, span - 1);
        for (int i = 0; i <= steps; i++) {
            final double t = (double) i / steps;
            final int drop = (int) Math.round(sag * 4.0 * t * (1.0 - t));
            final int y = selection.maxY() - drop;
            if (alongX) {
                positions.add(new BlockPos(selection.minX() + i, y, cross));
            } else {
                positions.add(new BlockPos(cross, y, selection.minZ() + i));
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon rope");
        send(context, result.summary());
        return 1;
    }

    private static int river(CommandContext<CommandSourceStack> context, int width, int depth)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final boolean alongX = selection.sizeX() >= selection.sizeZ();
        final int length = alongX ? selection.sizeX() : selection.sizeZ();
        final int crossSize = alongX ? selection.sizeZ() : selection.sizeX();
        final int halfWidth = Math.max(0, width / 2);
        final double amplitude = Math.max(0.0, (crossSize - width) * 0.3);
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        final Set<Long> visited = new LinkedHashSet<>();
        final int steps = Math.max(1, length - 1);
        for (int i = 0; i <= steps; i++) {
            final double t = (double) i / steps;
            final double wave = Math.sin(t * Math.PI * 3.0);
            final int center = (alongX ? selection.minZ() : selection.minX())
                    + (crossSize - 1) / 2 + (int) Math.round(amplitude * wave);
            for (int offset = -halfWidth; offset <= halfWidth; offset++) {
                final int cross = center + offset;
                if (alongX) {
                    if (cross < selection.minZ() || cross > selection.maxZ()) {
                        continue;
                    }
                    carveRiverColumn(level, selection, states, visited,
                            selection.minX() + i, cross, depth);
                } else {
                    if (cross < selection.minX() || cross > selection.maxX()) {
                        continue;
                    }
                    carveRiverColumn(level, selection, states, visited,
                            cross, selection.minZ() + i, depth);
                }
            }
        }
        return applyStates(context, level, states, "arceon river");
    }

    private static void carveRiverColumn(ServerLevel level, Selection selection,
                                         Map<BlockPos, BlockState> states, Set<Long> visited,
                                         int x, int z, int depth) {
        final long key = ((long) x << 32) ^ (z & 0xffffffffL);
        if (!visited.add(key)) {
            return;
        }
        int surface = -1;
        for (int y = selection.maxY(); y >= selection.minY(); y--) {
            if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                surface = y;
                break;
            }
        }
        if (surface < 0) {
            return;
        }
        for (int k = 0; k < depth; k++) {
            final int y = surface - k;
            if (y < level.getMinY()) {
                break;
            }
            final BlockPos pos = new BlockPos(x, y, z);
            states.put(pos, k == 0
                    ? Blocks.AIR.defaultBlockState()
                    : Blocks.WATER.defaultBlockState());
        }
    }

    private static int revolve(CommandContext<CommandSourceStack> context, double angleArg,
                               int stepsArg) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final List<Map.Entry<BlockPos, BlockState>> source = new ArrayList<>();
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    if (!state.isAir()) {
                        source.add(Map.entry(pos, state));
                    }
                }
            }
        }
        if (source.isEmpty()) {
            send(context, "Nothing to revolve");
            return 0;
        }
        final boolean fullCircle = Math.abs(angleArg) >= 359.999;
        final double total = fullCircle ? 360.0 : angleArg;
        final int steps = Math.max(2, stepsArg);
        final int copies = fullCircle ? Math.max(0, steps - 1) : steps;
        final double centerX = (selection.minX() + selection.maxX()) / 2.0 + 0.5;
        final double centerZ = (selection.minZ() + selection.maxZ()) / 2.0 + 0.5;
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        for (int step = 1; step <= copies; step++) {
            final double radians = Math.toRadians(total * step / steps);
            final double cos = Math.cos(radians);
            final double sin = Math.sin(radians);
            for (Map.Entry<BlockPos, BlockState> block : source) {
                final BlockPos pos = block.getKey();
                final double dx = pos.getX() + 0.5 - centerX;
                final double dz = pos.getZ() + 0.5 - centerZ;
                final int x = (int) Math.round(centerX + dx * cos - dz * sin - 0.5);
                final int z = (int) Math.round(centerZ + dx * sin + dz * cos - 0.5);
                final BlockPos target = new BlockPos(x, pos.getY(), z);
                if (states.containsKey(target)) {
                    continue;
                }
                final BlockState current = level.getBlockState(target);
                if (current.isAir() || current.canBeReplaced()) {
                    states.put(target, block.getValue());
                }
            }
        }
        return applyStates(context, level, states, "arceon revolve");
    }

    private static int text(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final String value = net.minecraft.commands.arguments.StringArgument.getString(context, "text").toUpperCase(Locale.ROOT);
        final Direction facing = player.getDirection();
        final boolean alongX = facing.getAxis() == Direction.Axis.Z;
        final int baseline = selection.minY() + Math.max(0, (selection.sizeY() - 5) / 2);
        final int cursorStart = alongX ? selection.minX() : selection.minZ();
        final int plane = alongX
                ? (facing == Direction.NORTH ? selection.minZ() : selection.maxZ())
                : (facing == Direction.WEST ? selection.minX() : selection.maxX());
        final Set<BlockPos> positions = new LinkedHashSet<>();
        int cursor = cursorStart;
        for (int index = 0; index < value.length(); index++) {
            final String rows = FONT.get(value.charAt(index));
            if (rows == null) {
                cursor += 4;
                continue;
            }
            final String[] glyph = rows.split("\\|");
            for (int row = 0; row < glyph.length; row++) {
                for (int column = 0; column < glyph[row].length(); column++) {
                    if (glyph[row].charAt(column) != '1') {
                        continue;
                    }
                    final int y = baseline + (glyph.length - 1 - row);
                    if (alongX) {
                        positions.add(new BlockPos(cursor + column, y, plane));
                    } else {
                        positions.add(new BlockPos(plane, y, cursor + column));
                    }
                }
            }
            cursor += 4;
        }
        if (positions.isEmpty()) {
            send(context, "Nothing to write");
            return 0;
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "arceon text");
        send(context, result.summary());
        return 1;
    }

    private static int smoothSnow(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final Map<Long, BlockPos> tops = new HashMap<>();
        for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
            for (int x = selection.minX(); x <= selection.maxX(); x++) {
                for (int y = selection.maxY(); y >= selection.minY(); y--) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        tops.put(key(x, z), new BlockPos(x, y, z));
                        break;
                    }
                }
            }
        }
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        for (Map.Entry<Long, BlockPos> entry : tops.entrySet()) {
            final BlockPos top = entry.getValue();
            final BlockState state = level.getBlockState(top);
            if (state.is(Blocks.SNOW)) {
                double sum = 0.0;
                int count = 0;
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        final BlockPos neighbour = tops.get(key(top.getX() + dx, top.getZ() + dz));
                        if (neighbour == null) {
                            continue;
                        }
                        final BlockState neighbourState = level.getBlockState(neighbour);
                        if (neighbourState.is(Blocks.SNOW)) {
                            sum += neighbourState.getValue(SnowLayerBlock.LAYERS);
                            count++;
                        }
                    }
                }
                if (count > 0) {
                    final int layers = Math.max(1, Math.min(8,
                            (int) Math.round(sum / count)));
                    if (state.getValue(SnowLayerBlock.LAYERS) != layers) {
                        states.put(top, state.setValue(SnowLayerBlock.LAYERS, layers));
                    }
                }
            } else if (!state.getFluidState().isEmpty()) {
                continue;
            } else {
                final BlockPos above = top.above();
                if (level.getBlockState(above).isAir()) {
                    states.put(above, Blocks.SNOW.defaultBlockState());
                }
            }
        }
        return applyStates(context, level, states, "arceon smoothsnow");
    }

    private static int road(CommandContext<CommandSourceStack> context, int width)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = player.level();
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final boolean alongX = selection.sizeX() >= selection.sizeZ();
        final int crossSize = alongX ? selection.sizeZ() : selection.sizeX();
        final int halfWidth = Math.max(0, width / 2);
        final int centerCross = (alongX ? selection.minZ() : selection.minX())
                + (crossSize - 1) / 2;
        final Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        final int length = alongX ? selection.sizeX() : selection.sizeZ();
        for (int i = 0; i < length; i++) {
            for (int offset = -halfWidth; offset <= halfWidth; offset++) {
                final int cross = centerCross + offset;
                final int x = alongX ? selection.minX() + i : cross;
                final int z = alongX ? cross : selection.minZ() + i;
                if (x < selection.minX() || x > selection.maxX()
                        || z < selection.minZ() || z > selection.maxZ()) {
                    continue;
                }
                int surface = -1;
                for (int y = selection.maxY(); y >= selection.minY(); y--) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        surface = y;
                        break;
                    }
                }
                if (surface < 0) {
                    continue;
                }
                final BlockPos top = new BlockPos(x, surface, z);
                states.put(top, pattern.next(level.getRandom()));
                for (int clear = 1; clear <= 2; clear++) {
                    final BlockPos above = top.above(clear);
                    if (!level.getBlockState(above).isAir()) {
                        states.put(above, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        return applyStates(context, level, states, "arceon road");
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static int applyStates(CommandContext<CommandSourceStack> context, ServerLevel level,
                                   Map<BlockPos, BlockState> states, String description)
            throws CommandSyntaxException {
        final List<BlockChange> changes = new ArrayList<>(states.size());
        for (Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
            final BlockPos pos = entry.getKey();
            if (level.isOutsideBuildHeight(pos)) {
                continue;
            }
            final BlockState current = level.getBlockState(pos);
            if (!current.equals(entry.getValue())) {
                changes.add(new BlockChange(pos, entry.getValue(), null, current));
            }
        }
        return apply(context, CommandSupport.player(context), level, changes, states.size(),
                description);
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
