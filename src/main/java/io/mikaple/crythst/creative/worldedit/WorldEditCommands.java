package io.mikaple.crythst.creative.worldedit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.axiom.AxiomConfigs;
import io.mikaple.crythst.creative.blueprint.BlueprintService;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.gobrush.HeightmapRegistry;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.shape.Shapes;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * WorldEdit/FAWE-compatible command subset.
 *
 * <p>All commands delegate to {@link EditEngine}; this class only parses
 * arguments and chooses a shape. The same shape/pattern/mask code is reused by
 * the brush and plot modules.</p>
 */
public final class WorldEditCommands {
    private static final int MAX_VOLUME = 1_000_000;
    private static final List<String> ALIASES = List.of(
            "wand", "pos1", "pos2", "hpos1", "hpos2", "sel",
            "set", "replace", "walls", "faces", "outline", "line",
            "sphere", "hsphere", "cyl", "hcyl", "cone",
            "overlay", "lay", "center", "pyramid", "hpyramid", "naturalize", "hollow",
            "move", "stack", "place", "limit", "fast",
            "copy", "cut", "paste", "rotate", "flip", "undo", "redo", "clear",
            "size", "count", "distr", "expand", "contract", "shift", "outset", "inset",
            "up", "ceil", "thru", "jumpto", "help");

    private WorldEditCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("creative")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.WORLD_EDIT)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .then(Commands.literal("wand").executes(WorldEditCommands::wand))
                .then(pos("pos1", true))
                .then(pos("pos2", false))
                .then(hpos("hpos1", true))
                .then(hpos("hpos2", false))
                .then(Commands.literal("sel").executes(WorldEditCommands::selectionInfo))
                .then(set())
                .then(replace())
                .then(shape("walls", ShapeKind.WALLS))
                .then(shape("faces", ShapeKind.FACES))
                .then(shape("outline", ShapeKind.OUTLINE))
                .then(line())
                .then(overlay())
                .then(lay())
                .then(center())
                .then(pyramid("pyramid", false))
                .then(pyramid("hpyramid", true))
                .then(naturalize())
                .then(hollow())
                .then(move())
                .then(stack())
                .then(sphere("sphere", false))
                .then(sphere("hsphere", true))
                .then(cylinder("cyl", false))
                .then(cylinder("hcyl", true))
                .then(cone())
                .then(Commands.literal("copy").executes(WorldEditCommands::copy))
                .then(Commands.literal("cut").executes(WorldEditCommands::cut))
                .then(Commands.literal("paste").executes(WorldEditCommands::paste))
                .then(Commands.literal("place").executes(WorldEditCommands::place))
                .then(Commands.literal("rotate")
                        .then(Commands.argument("angle", IntegerArgumentType.integer())
                                .executes(WorldEditCommands::rotate)))
                .then(Commands.literal("flip")
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .suggests((context, builder) -> {
                                    for (String value : List.of("north", "south", "east", "west")) {
                                        builder.suggest(value);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(WorldEditCommands::flip)))
                .then(Commands.literal("limit")
                        .executes(WorldEditCommands::showLimit)
                        .then(Commands.argument("blocks", IntegerArgumentType.integer(1))
                                .executes(WorldEditCommands::setLimit)))
                .then(Commands.literal("fast").executes(WorldEditCommands::toggleFast))
                .then(Commands.literal("reload").executes(WorldEditCommands::reload))
                .then(Commands.literal("undo").executes(WorldEditCommands::undo))
                .then(Commands.literal("redo").executes(WorldEditCommands::redo))
                .then(Commands.literal("clear").executes(WorldEditCommands::clear))
                .then(Commands.literal("size").executes(WorldEditCommands::size))
                .then(Commands.literal("count")
                        .executes(context -> count(context, null))
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions::mask)
                                .executes(context -> count(context, "mask"))))
                .then(Commands.literal("distr").executes(WorldEditCommands::distr))
                .then(Commands.literal("expand")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(context -> expand(context, "me"))
                                .then(Commands.argument("direction", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            for (String value : List.of("north", "south", "east",
                                                    "west", "up", "down", "all")) {
                                                builder.suggest(value);
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> expand(context, "direction")))))
                .then(Commands.literal("contract")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(context -> contract(context, "me"))
                                .then(Commands.argument("direction", StringArgumentType.word())
                                        .executes(context -> contract(context, "direction")))))
                .then(Commands.literal("shift")
                        .then(Commands.argument("amount", IntegerArgumentType.integer())
                                .executes(context -> shift(context, "me"))
                                .then(Commands.argument("direction", StringArgumentType.word())
                                        .executes(context -> shift(context, "direction")))))
                .then(Commands.literal("outset")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(WorldEditCommands::outset)))
                .then(Commands.literal("inset")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(WorldEditCommands::inset)))
                .then(Commands.literal("up")
                        .executes(context -> up(context, 1))
                        .then(Commands.argument("height", IntegerArgumentType.integer(1))
                                .executes(context -> up(context,
                                        IntegerArgumentType.getInteger(context, "height")))))
                .then(Commands.literal("ceil").executes(WorldEditCommands::ceil))
                .then(Commands.literal("thru").executes(WorldEditCommands::thru))
                .then(Commands.literal("jumpto").executes(WorldEditCommands::jumpto))
                .then(Commands.literal("dimensions").executes(WorldEditCommands::dimensions)
                        .then(Commands.literal("add")
                                .then(Commands.argument("dimension", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            for (String value : List.of("minecraft:overworld",
                                                    "minecraft:the_nether", "minecraft:the_end")) {
                                                builder.suggest(value);
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(WorldEditCommands::addDimension)))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("dimension", StringArgumentType.word())
                                        .suggests((context, builder) -> {
                                            for (String value : CreativeDimensions.enabled()) {
                                                builder.suggest(value);
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(WorldEditCommands::removeDimension))))
                .then(Commands.literal("help").executes(WorldEditCommands::help));

        final CommandNode<CommandSourceStack> registered = dispatcher.register(root);
        for (String pluginAlias : List.of("we", "worldedit", "fawe", "fastasyncworldedit")) {
            dispatcher.register(Commands.literal(pluginAlias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.WORLD_EDIT)
                            && CreativeDimensions.isEnabled(source.getLevel()))
                    .redirect(registered));
        }
        for (String alias : ALIASES) {
            final CommandNode<CommandSourceStack> child = registered.getChild(alias);
            if (child == null) {
                continue;
            }
            final var aliasNode = Commands.literal("/" + alias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.WORLD_EDIT)
                            && CreativeDimensions.isEnabled(source.getLevel()))
                    .redirect(child);
            if (child.getCommand() != null) {
                // A bare redirect is not executable at the end of input; carry
                // the target command so //undo, //redo, //wand etc. execute.
                aliasNode.executes(child.getCommand());
            }
            dispatcher.register(aliasNode);
        }
    }

    // ------------------------------------------------------------------
    // Node builders
    // ------------------------------------------------------------------

    private static LiteralArgumentBuilder<CommandSourceStack> pos(String name, boolean first) {
        return Commands.literal(name).executes(context -> setPos(context, first, false));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> hpos(String name, boolean first) {
        return Commands.literal(name).executes(context -> setPos(context, first, true));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> set() {
        return Commands.literal("set")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::set));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> replace() {
        return Commands.literal("replace")
                .then(Commands.argument("mask", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::mask)
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .suggests(CommandSuggestions::pattern)
                                .executes(WorldEditCommands::replace)));
    }

    private enum ShapeKind {
        WALLS, FACES, OUTLINE
    }

    private static LiteralArgumentBuilder<CommandSourceStack> shape(String name, ShapeKind kind) {
        return Commands.literal(name)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(context -> applyShape(context, kind)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> line() {
        return Commands.literal("line")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::line));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> overlay() {
        return Commands.literal("overlay")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::overlay));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lay() {
        return Commands.literal("lay")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::overlay));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> center() {
        return Commands.literal("center")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::center));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pyramid(String name, boolean hollow) {
        return Commands.literal(name)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .then(Commands.argument("size", IntegerArgumentType.integer(1))
                                .executes(context -> pyramid(context, hollow,
                                        IntegerArgumentType.getInteger(context, "size")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> naturalize() {
        return Commands.literal("naturalize").executes(WorldEditCommands::naturalize);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> hollow() {
        return Commands.literal("hollow")
                .executes(WorldEditCommands::hollow)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(WorldEditCommands::hollow));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> move() {
        return Commands.literal("move")
                .then(Commands.argument("amount", IntegerArgumentType.integer())
                        .executes(context -> move(context, "me"))
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .executes(context -> move(context, "direction"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stack() {
        return Commands.literal("stack")
                .then(Commands.argument("count", IntegerArgumentType.integer(1))
                        .executes(context -> stack(context, "me"))
                        .then(Commands.argument("direction", StringArgumentType.word())
                                .executes(context -> stack(context, "direction"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> sphere(String name, boolean hollow) {
        return Commands.literal(name)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(context -> sphere(context, hollow, 3.0))
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(0.5))
                                .executes(context -> sphere(context, hollow,
                                        DoubleArgumentType.getDouble(context, "radius")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> cylinder(String name, boolean hollow) {
        return Commands.literal(name)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(context -> cylinder(context, hollow, 3.0, 1))
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(0.5))
                                .executes(context -> cylinder(context, hollow,
                                        DoubleArgumentType.getDouble(context, "radius"), 1))
                                .then(Commands.argument("height", IntegerArgumentType.integer(1))
                                        .executes(context -> cylinder(context, hollow,
                                                DoubleArgumentType.getDouble(context, "radius"),
                                                IntegerArgumentType.getInteger(context, "height"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> cone() {
        return Commands.literal("cone")
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .suggests(CommandSuggestions::pattern)
                        .executes(context -> cone(context, 3.0, 5))
                        .then(Commands.argument("radius", DoubleArgumentType.doubleArg(0.5))
                                .executes(context -> cone(context,
                                        DoubleArgumentType.getDouble(context, "radius"), 5))
                                .then(Commands.argument("height", IntegerArgumentType.integer(1))
                                        .executes(context -> cone(context,
                                                DoubleArgumentType.getDouble(context, "radius"),
                                                IntegerArgumentType.getInteger(context, "height"))))));
    }

    // ------------------------------------------------------------------
    // Implementations
    // ------------------------------------------------------------------

    private static int wand(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ItemStack stack = new ItemStack(Items.WOODEN_AXE);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.literal("Creative Selection Wand").withStyle(ChatFormatting.AQUA));
        player.getInventory().add(stack);
        Messages.send(player, Messages.success("Selection wand added (left/right click)"));
        return 1;
    }

    private static int setPos(CommandContext<CommandSourceStack> context, boolean first,
                              boolean raycast) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final BlockPos pos;
        if (raycast) {
            final HitResult hit = player.pick(128.0, 0.0F, false);
            if (!(hit instanceof BlockHitResult blockHit)) {
                Messages.send(player, Messages.error("No block in range"));
                return 0;
            }
            pos = blockHit.getBlockPos();
        } else {
            pos = player.blockPosition();
        }
        final CreativeSession session = CommandSupport.session(context);
        final Selection current = session.selection();
        final Selection next = current == null
                || !current.dimension().equals(player.level().dimension())
                ? Selection.of(player.level().dimension(), pos, pos)
                : (first ? current.withFirst(pos) : current.withSecond(pos));
        session.setSelection(next);
        Messages.send(player, Messages.success((first ? "Position 1: " : "Position 2: ")
                + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
        return 1;
    }

    private static int selectionInfo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        Messages.send(CommandSupport.player(context),
                Messages.info("Selection " + selection.describe()
                        + " volume=" + selection.volume()));
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = collect(selection, false);
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, "set");
        report(context, result);
        return 1;
    }

    private static int replace(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockMask mask = CommandSupport.mask(context, "mask");
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = collect(selection, false);
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, mask, MAX_VOLUME, "replace");
        report(context, result);
        return 1;
    }

    private static int applyShape(CommandContext<CommandSourceStack> context, ShapeKind kind)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final Shapes.Sink sink = (x, y, z) -> {
            if (positions.size() >= MAX_VOLUME) {
                return false;
            }
            positions.add(new BlockPos(x, y, z));
            return true;
        };
        switch (kind) {
            case WALLS -> Shapes.walls(selection, sink);
            case FACES -> Shapes.faces(selection, sink);
            case OUTLINE -> Shapes.cuboid(selection.min(), selection.max(), true, sink);
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, kind.name().toLowerCase(Locale.ROOT));
        report(context, result);
        return 1;
    }

    private static int line(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.line(selection.first(), selection.second(), (x, y, z) -> {
            if (positions.size() >= MAX_VOLUME) {
                return false;
            }
            positions.add(new BlockPos(x, y, z));
            return true;
        });
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, "line");
        report(context, result);
        return 1;
    }

    private static int sphere(CommandContext<CommandSourceStack> context, boolean hollow,
                              double radius) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final BlockPos center = player.blockPosition();
        Shapes.sphere(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                radius, radius, radius, hollow, (x, y, z) -> {
                    if (positions.size() >= MAX_VOLUME) {
                        return false;
                    }
                    positions.add(new BlockPos(x, y, z));
                    return true;
                });
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, hollow ? "hsphere" : "sphere");
        report(context, result);
        return 1;
    }

    private static int cylinder(CommandContext<CommandSourceStack> context, boolean hollow,
                                double radius, int height) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final BlockPos center = player.blockPosition();
        final int minY = center.getY() - height / 2;
        final int maxY = center.getY() + (height - 1) / 2;
        Shapes.cylinder(center.getX() + 0.5, center.getZ() + 0.5, radius, minY, maxY,
                hollow, (x, y, z) -> {
                    if (positions.size() >= MAX_VOLUME) {
                        return false;
                    }
                    positions.add(new BlockPos(x, y, z));
                    return true;
                });
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, hollow ? "hcyl" : "cyl");
        report(context, result);
        return 1;
    }

    private static int cone(CommandContext<CommandSourceStack> context, double radius, int height)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final BlockPos center = player.blockPosition();
        Shapes.cone(center.getX() + 0.5, center.getZ() + 0.5, radius,
                center.getY(), height, false, (x, y, z) -> {
                    if (positions.size() >= MAX_VOLUME) {
                        return false;
                    }
                    positions.add(new BlockPos(x, y, z));
                    return true;
                });
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, "cone");
        report(context, result);
        return 1;
    }

    private static int overlay(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final ServerLevel level = CommandSupport.level(context);
        for (int x = selection.minX(); x <= selection.maxX(); x++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int y = selection.maxY(); y >= selection.minY(); y--) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        positions.add(pos);
                        break;
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), level, positions, pattern, null,
                MAX_VOLUME, "overlay");
        report(context, result);
        return 1;
    }

    private static int center(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final BlockPos center = new BlockPos(
                (selection.minX() + selection.maxX()) / 2,
                (selection.minY() + selection.maxY()) / 2,
                (selection.minZ() + selection.maxZ()) / 2);
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), List.of(center),
                pattern, null, 1, "center");
        report(context, result);
        return 1;
    }

    private static int pyramid(CommandContext<CommandSourceStack> context, boolean hollow,
                               int size) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final List<BlockPos> positions = new ArrayList<>();
        final BlockPos center = player.blockPosition();
        Shapes.pyramid(center.getX(), center.getY(), center.getZ(), size, hollow, (x, y, z) -> {
            if (positions.size() >= MAX_VOLUME) {
                return false;
            }
            positions.add(new BlockPos(x, y, z));
            return true;
        });
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, hollow ? "hpyramid" : "pyramid");
        report(context, result);
        return 1;
    }

    private static int naturalize(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = CommandSupport.level(context);
        final List<io.mikaple.crythst.api.world.BlockChange> changes = new ArrayList<>();
        for (int x = selection.minX(); x <= selection.maxX(); x++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int y = selection.minY(); y <= selection.maxY(); y++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos).isAir()) {
                        continue;
                    }
                    final int fromTop = selection.maxY() - y;
                    final BlockState state = fromTop <= 2
                            ? Blocks.DIRT.defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    changes.add(io.mikaple.crythst.api.world.BlockChange.of(pos, state));
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), level, changes, changes.size(), 0, false,
                "naturalize");
        report(context, result);
        return 1;
    }

    private static int hollow(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final List<BlockPos> positions = new ArrayList<>();
        final boolean hasPattern = context.getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("pattern"));
        final BlockPattern pattern = hasPattern
                ? CommandSupport.pattern(context, "pattern")
                : BlockPattern.of(Blocks.AIR.defaultBlockState());
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final boolean shell = x == selection.minX() || x == selection.maxX()
                            || y == selection.minY() || y == selection.maxY()
                            || z == selection.minZ() || z == selection.maxZ();
                    if (!shell) {
                        positions.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context), positions,
                pattern, null, MAX_VOLUME, "hollow");
        report(context, result);
        return 1;
    }

    private static int move(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = CommandSupport.level(context);
        final BlockPos offset = directionOffset(context, directionName,
                IntegerArgumentType.getInteger(context, "amount"));
        final io.mikaple.crythst.integration.minecraft.world.RegionSnapshot snapshot =
                io.mikaple.crythst.integration.minecraft.world.RegionSnapshot.capture(
                        level, selection.bounds(), true);
        final Clipboard clipboard = new Clipboard(level.dimension(), snapshot, selection.min());
        EditEngine.applyPositions(CommandSupport.session(context), level,
                collect(selection, false), BlockPattern.of(Blocks.AIR.defaultBlockState()),
                null, MAX_VOLUME, "move clear");
        final List<io.mikaple.crythst.api.world.BlockChange> changes =
                clipboard.pasteChanges(selection.min().offset(offset), true);
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), level, changes, changes.size(), 0, false,
                "move");
        report(context, result);
        return 1;
    }

    private static int stack(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = CommandSupport.level(context);
        final int count = IntegerArgumentType.getInteger(context, "count");
        final BlockPos step = directionOffset(context, directionName, 1);
        final io.mikaple.crythst.integration.minecraft.world.RegionSnapshot snapshot =
                io.mikaple.crythst.integration.minecraft.world.RegionSnapshot.capture(
                        level, selection.bounds(), true);
        final Clipboard clipboard = new Clipboard(level.dimension(), snapshot, selection.min());
        final List<io.mikaple.crythst.api.world.BlockChange> changes = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            changes.addAll(clipboard.pasteChanges(
                    selection.min().offset(step.getX() * i, step.getY() * i, step.getZ() * i),
                    true));
        }
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), level, changes, changes.size(), 0, false,
                "stack");
        report(context, result);
        return 1;
    }

    private static BlockPos directionOffset(CommandContext<CommandSourceStack> context,
                                            String directionName, int amount)
            throws CommandSyntaxException {
        final String token = directionName.equals("me") || directionName.equals("direction")
                ? CommandSupport.player(context).getDirection().getName()
                : CommandSupport.lower(context, directionName);
        final Direction direction = parseDirection(token, CommandSupport.player(context));
        return switch (direction) {
            case UP -> new BlockPos(0, amount, 0);
            case DOWN -> new BlockPos(0, -amount, 0);
            case NORTH -> new BlockPos(0, 0, -amount);
            case SOUTH -> new BlockPos(0, 0, amount);
            case WEST -> new BlockPos(-amount, 0, 0);
            case EAST -> new BlockPos(amount, 0, 0);
        };
    }

    private static int copy(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final RegionSnapshot snapshot = RegionSnapshot.capture(
                CommandSupport.level(context), selection.bounds(), true);
        CommandSupport.session(context).setClipboard(
                new Clipboard(player.level().dimension(), snapshot, selection.min()));
        Messages.send(player, Messages.success("Copied " + selection.describe()
                + " (" + snapshot.volume() + " blocks)"));
        return 1;
    }

    private static int cut(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final RegionSnapshot snapshot = RegionSnapshot.capture(
                CommandSupport.level(context), selection.bounds(), true);
        final CreativeSession session = CommandSupport.session(context);
        session.setClipboard(new Clipboard(player.level().dimension(), snapshot, selection.min()));
        final EditEngine.Result result = EditEngine.applyPositions(session,
                CommandSupport.level(context), collect(selection, false),
                BlockPattern.of(Blocks.AIR.defaultBlockState()), null, MAX_VOLUME, "cut");
        Messages.send(player, Messages.success("Cut " + selection.describe() + "; " + result.summary()));
        return 1;
    }

    private static int paste(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        final Clipboard clipboard = session.clipboard();
        if (clipboard == null) {
            final io.mikaple.crythst.api.blueprint.Blueprint blueprint = session.blueprint();
            if (blueprint != null) {
                final EditEngine.Result result = BlueprintService.paste(session,
                        CommandSupport.level(context), blueprint, player.blockPosition());
                Messages.send(player, Messages.success("Pasted " + blueprint.name()
                        + "; " + result.summary()));
                return 1;
            }
            throw CommandErrors.NO_CLIPBOARD.create();
        }
        final List<io.mikaple.crythst.api.world.BlockChange> changes =
                clipboard.pasteChanges(player.blockPosition(), true);
        final EditEngine.Result result = EditEngine.applyChanges(session,
                CommandSupport.level(context), changes, changes.size(), 0, false, "paste");
        Messages.send(player, Messages.success("Pasted " + clipboard.describe()
                + "; " + result.summary()));
        return 1;
    }

    private static int place(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final CreativeSession session = CommandSupport.session(context);
        final Clipboard clipboard = session.clipboard();
        if (clipboard == null) {
            final io.mikaple.crythst.api.blueprint.Blueprint blueprint = session.blueprint();
            if (blueprint == null) {
                throw CommandErrors.NO_CLIPBOARD.create();
            }
            final EditEngine.Result result = BlueprintService.paste(session,
                    CommandSupport.level(context), blueprint, player.blockPosition());
            Messages.send(player, Messages.success("Placed " + blueprint.name()
                    + "; " + result.summary()));
            return 1;
        }
        final List<io.mikaple.crythst.api.world.BlockChange> changes =
                clipboard.pasteChanges(player.blockPosition(), true);
        final EditEngine.Result result = EditEngine.applyChanges(session,
                CommandSupport.level(context), changes, changes.size(), 0, false, "place");
        Messages.send(player, Messages.success("Placed " + clipboard.describe()
                + "; " + result.summary()));
        return 1;
    }

    private static int showLimit(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        Messages.send(CommandSupport.player(context), Messages.info("Block limit: "
                + CommandSupport.session(context).blockLimit()
                + " fast=" + CommandSupport.session(context).fastMode()));
        return 1;
    }

    private static int setLimit(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final int limit = IntegerArgumentType.getInteger(context, "blocks");
        final CreativeSession session = CommandSupport.session(context);
        session.setBlockLimit(limit);
        Messages.send(CommandSupport.player(context),
                Messages.success("Block limit: " + session.blockLimit()));
        return 1;
    }

    private static int toggleFast(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        session.setFastMode(!session.fastMode());
        Messages.send(CommandSupport.player(context),
                Messages.success("Fast mode: " + session.fastMode()));
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CreativeConfigs.reload();
        AxiomConfigs.reload();
        HeightmapRegistry.reload();
        Messages.send(CommandSupport.player(context), Messages.success("Reloaded config"));
        return 1;
    }

    private static int rotate(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Clipboard clipboard = CommandSupport.session(context).clipboard();
        if (clipboard == null) {
            throw CommandErrors.NO_CLIPBOARD.create();
        }
        final int angle = IntegerArgumentType.getInteger(context, "angle");
        final Rotation rotation = switch (((angle % 360) + 360) % 360) {
            case 90 -> Rotation.CLOCKWISE_90;
            case 180 -> Rotation.CLOCKWISE_180;
            case 270 -> Rotation.COUNTERCLOCKWISE_90;
            case 0 -> Rotation.NONE;
            default -> throw CommandErrors.BAD_NUMBER.create();
        };
        clipboard.rotate(rotation);
        Messages.send(CommandSupport.player(context),
                Messages.success("Clipboard rotation: " + rotation));
        return 1;
    }

    private static int flip(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Clipboard clipboard = CommandSupport.session(context).clipboard();
        if (clipboard == null) {
            throw CommandErrors.NO_CLIPBOARD.create();
        }
        final String direction = CommandSupport.lower(context, "direction");
        final Mirror mirror = switch (direction) {
            case "north", "south", "z" -> Mirror.FRONT_BACK;
            case "east", "west", "x" -> Mirror.LEFT_RIGHT;
            default -> throw CommandErrors.BAD_NUMBER.create();
        };
        clipboard.mirror(mirror);
        Messages.send(CommandSupport.player(context),
                Messages.success("Clipboard mirror: " + mirror));
        return 1;
    }

    private static int undo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final var entry = session.popUndo();
        if (entry == null) {
            throw CommandErrors.NOTHING_TO_UNDO.create();
        }
        if (!entry.dimension().equals(CommandSupport.level(context).dimension())) {
            session.pushUndo(entry);
            Messages.send(CommandSupport.player(context),
                    Messages.error("That edit belongs to another dimension"));
            return 0;
        }
        final EditEngine.Result result = EditEngine.undo(session,
                CommandSupport.level(context), entry);
        session.pushRedo(entry);
        Messages.send(CommandSupport.player(context),
                Messages.success("Undid " + entry.description() + "; " + result.summary()));
        return 1;
    }

    private static int redo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final var entry = session.popRedo();
        if (entry == null) {
            throw CommandErrors.NOTHING_TO_REDO.create();
        }
        if (!entry.dimension().equals(CommandSupport.level(context).dimension())) {
            session.pushRedo(entry);
            Messages.send(CommandSupport.player(context),
                    Messages.error("That edit belongs to another dimension"));
            return 0;
        }
        final EditEngine.Result result = EditEngine.redo(session,
                CommandSupport.level(context), entry);
        session.pushUndo(entry);
        Messages.send(CommandSupport.player(context),
                Messages.success("Redid " + entry.description() + "; " + result.summary()));
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), CommandSupport.level(context),
                collect(selection, false), BlockPattern.of(Blocks.AIR.defaultBlockState()),
                null, MAX_VOLUME, "clear");
        report(context, result);
        return 1;
    }

    private static int size(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        Messages.send(CommandSupport.player(context),
                Messages.info("Selection " + selection.describe()
                        + " volume=" + selection.volume()));
        return 1;
    }

    private static int count(CommandContext<CommandSourceStack> context, String maskName)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final BlockMask mask = maskName == null ? null : CommandSupport.mask(context, maskName);
        final ServerLevel level = CommandSupport.level(context);
        long count = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    if (mask == null || mask.test(BlockMask.lookup(level), pos, state)) {
                        count++;
                    }
                }
            }
        }
        Messages.send(CommandSupport.player(context),
                Messages.info("Count: " + count + "/" + selection.volume()));
        return 1;
    }

    private static int distr(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = CommandSupport.level(context);
        final Map<BlockState, Long> counts = new LinkedHashMap<>();
        long total = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    counts.merge(state, 1L, Long::sum);
                    total++;
                }
            }
        }
        final List<Map.Entry<BlockState, Long>> entries = counts.entrySet().stream()
                .sorted(Map.Entry.<BlockState, Long>comparingByValue().reversed())
                .limit(20).toList();
        final ServerPlayer player = CommandSupport.player(context);
        Messages.send(player, Messages.info("Distribution (" + total + " blocks):"));
        for (Map.Entry<BlockState, Long> entry : entries) {
            final String state = net.minecraft.commands.arguments.blocks.BlockStateParser
                    .serialize(entry.getKey());
            Messages.send(player, Component.literal("  " + state + "  "
                    + String.format(Locale.ROOT, "%.1f%%", entry.getValue() * 100.0 / total))
                    .withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    private static int expand(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        return resize(context, amount, directionName, true);
    }

    private static int contract(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        return resize(context, amount, directionName, false);
    }

    private static int resize(CommandContext<CommandSourceStack> context, int amount,
                              String directionName, boolean expand) throws CommandSyntaxException {
        final CreativeSession session = CommandSupport.session(context);
        final Selection selection = CommandSupport.selection(context);
        final String token = directionName.equals("me") || directionName.equals("direction")
                ? CommandSupport.player(context).getDirection().getName()
                : CommandSupport.lower(context, directionName);
        int minX = selection.minX();
        int minY = selection.minY();
        int minZ = selection.minZ();
        int maxX = selection.maxX();
        int maxY = selection.maxY();
        int maxZ = selection.maxZ();
        final boolean all = token.equals("all");
        final Direction direction = all ? null
                : parseDirection(token, CommandSupport.player(context));
        if (expand) {
            if (all || direction == Direction.UP) {
                maxY += amount;
            }
            if (all || direction == Direction.DOWN) {
                minY -= amount;
            }
            if (all || direction == Direction.NORTH) {
                minZ -= amount;
            }
            if (all || direction == Direction.SOUTH) {
                maxZ += amount;
            }
            if (all || direction == Direction.WEST) {
                minX -= amount;
            }
            if (all || direction == Direction.EAST) {
                maxX += amount;
            }
        } else {
            if (all || direction == Direction.UP) {
                maxY -= Math.min(amount, maxY - minY);
            }
            if (all || direction == Direction.DOWN) {
                minY += Math.min(amount, maxY - minY);
            }
            if (all || direction == Direction.NORTH) {
                minZ += Math.min(amount, maxZ - minZ);
            }
            if (all || direction == Direction.SOUTH) {
                maxZ -= Math.min(amount, maxZ - minZ);
            }
            if (all || direction == Direction.WEST) {
                minX += Math.min(amount, maxX - minX);
            }
            if (all || direction == Direction.EAST) {
                maxX -= Math.min(amount, maxX - minX);
            }
        }
        final Selection updated = new Selection(selection.dimension(),
                new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
        session.setSelection(updated);
        Messages.send(CommandSupport.player(context),
                Messages.success("Selection: " + updated.describe()));
        return 1;
    }

    private static int shift(CommandContext<CommandSourceStack> context, String directionName)
            throws CommandSyntaxException {
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        final Selection selection = CommandSupport.selection(context);
        final String token = directionName.equals("me") || directionName.equals("direction")
                ? CommandSupport.player(context).getDirection().getName()
                : CommandSupport.lower(context, directionName);
        final Direction direction = parseDirection(token, CommandSupport.player(context));
        final Selection updated = switch (direction) {
            case UP -> selection.shift(0, amount, 0);
            case DOWN -> selection.shift(0, -amount, 0);
            case NORTH -> selection.shift(0, 0, -amount);
            case SOUTH -> selection.shift(0, 0, amount);
            case WEST -> selection.shift(-amount, 0, 0);
            case EAST -> selection.shift(amount, 0, 0);
        };
        CommandSupport.session(context).setSelection(updated);
        Messages.send(CommandSupport.player(context),
                Messages.success("Selection: " + updated.describe()));
        return 1;
    }

    private static int outset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        final Selection selection = CommandSupport.selection(context).expand(amount, amount, amount);
        CommandSupport.session(context).setSelection(selection);
        Messages.send(CommandSupport.player(context),
                Messages.success("Selection: " + selection.describe()));
        return 1;
    }

    private static int inset(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final int amount = IntegerArgumentType.getInteger(context, "amount");
        final Selection selection = CommandSupport.selection(context);
        final Selection updated = selection.expand(
                -Math.min(amount, (selection.sizeX() - 1) / 2),
                -Math.min(amount, (selection.sizeY() - 1) / 2),
                -Math.min(amount, (selection.sizeZ() - 1) / 2));
        CommandSupport.session(context).setSelection(updated);
        Messages.send(CommandSupport.player(context),
                Messages.success("Selection: " + updated.describe()));
        return 1;
    }

    private static int up(CommandContext<CommandSourceStack> context, int height)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        player.teleportTo(player.getX(), player.getY() + height, player.getZ());
        Messages.send(player, Messages.success("Moved up " + height));
        return 1;
    }

    private static int ceil(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = CommandSupport.level(context);
        final BlockPos base = player.blockPosition();
        for (int y = base.getY() + 1; y <= level.getMaxY(); y++) {
            if (level.getBlockState(new BlockPos(base.getX(), y, base.getZ())).isAir()) {
                player.teleportTo(base.getX() + 0.5, y, base.getZ() + 0.5);
                Messages.send(player, Messages.success("Moved to ceiling at y=" + y));
                return 1;
            }
        }
        Messages.send(player, Messages.error("No free space above"));
        return 0;
    }

    private static int thru(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = CommandSupport.level(context);
        final Vec3 look = player.getLookAngle();
        final BlockPos base = player.blockPosition();
        boolean leftSolid = false;
        for (int i = 1; i <= 128; i++) {
            final BlockPos pos = new BlockPos(
                    (int) Math.floor(base.getX() + 0.5 + look.x * i),
                    (int) Math.floor(base.getY() + 0.5 + look.y * i),
                    (int) Math.floor(base.getZ() + 0.5 + look.z * i));
            final boolean air = level.getBlockState(pos).isAir();
            if (!air) {
                leftSolid = true;
            } else if (leftSolid) {
                player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                Messages.send(player, Messages.success("Moved through to " + pos.toShortString()));
                return 1;
            }
        }
        Messages.send(player, Messages.error("No free space through the wall"));
        return 0;
    }

    private static int jumpto(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final HitResult hit = player.pick(128.0, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            Messages.send(player, Messages.error("No block in range"));
            return 0;
        }
        final BlockPos pos = blockHit.getBlockPos().above();
        player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        Messages.send(player, Messages.success("Jumped to " + pos.toShortString()));
        return 1;
    }

    private static int dimensions(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("Enabled dimensions: "
                + String.join(", ", CreativeDimensions.enabled())
                + "\nConfig: " + CreativeDimensions.configPath()
                + "\nNether and End are disabled by default.")
                .withStyle(ChatFormatting.GRAY);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int addDimension(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.ROOT + ".config");
        final String id = StringArgumentType.getString(context, "dimension");
        final boolean added = CreativeDimensions.add(id);
        final ServerPlayer player = context.getSource().getPlayer();
        final Component text = added
                ? Messages.success("Enabled creative tools in " + id)
                : Messages.error("Dimension already enabled or invalid: " + id);
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return added ? 1 : 0;
    }

    private static int removeDimension(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSupport.require(context.getSource(), CreativePermissions.ROOT + ".config");
        final String id = StringArgumentType.getString(context, "dimension");
        final boolean removed = CreativeDimensions.remove(id);
        final ServerPlayer player = context.getSource().getPlayer();
        final Component text = removed
                ? Messages.success("Disabled creative tools in " + id)
                : Messages.error("Dimension not enabled or would leave the list empty: " + id);
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return removed ? 1 : 0;
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final ServerPlayer player = context.getSource().getPlayer();
        final Component lines = Component.literal("""
                /creative wand | pos1 | pos2 | hpos1 | hpos2 | sel
                /creative set <pattern> | replace <mask> <pattern>
                /creative walls|faces|outline|line <pattern>
                /creative sphere|hsphere|cyl|hcyl|cone <pattern> [radius] [height]
                /creative copy|cut|paste|rotate <angle>|flip <direction>
                /creative undo|redo|clear|size|count [mask]|distr
                /creative expand|contract|shift <amount> [direction] | outset|inset <amount>
                /creative up|ceil|thru|jumpto
                /creative dimensions [add|remove] <dimension>
                Short aliases: //set, //copy, //paste, //undo, ...
                Nether and End are disabled by default; enable with /creative dimensions add.
                """).withStyle(ChatFormatting.GRAY);
        if (player != null) {
            Messages.send(player, lines);
        } else {
            context.getSource().sendSuccess(() -> lines, false);
        }
        return 1;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static List<BlockPos> collect(Selection selection, boolean hollow) {
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.cuboid(selection.min(), selection.max(), hollow, (x, y, z) -> {
            if (positions.size() >= MAX_VOLUME) {
                return false;
            }
            positions.add(new BlockPos(x, y, z));
            return true;
        });
        return positions;
    }

    private static Direction parseDirection(String token, ServerPlayer player) {
        return switch (token.toLowerCase(Locale.ROOT)) {
            case "north", "n" -> Direction.NORTH;
            case "south", "s" -> Direction.SOUTH;
            case "east", "e" -> Direction.EAST;
            case "west", "w" -> Direction.WEST;
            case "up", "u" -> Direction.UP;
            case "down", "d" -> Direction.DOWN;
            case "me", "forward", "f" -> player.getDirection();
            default -> player.getDirection();
        };
    }

    private static void report(CommandContext<CommandSourceStack> context,
                               EditEngine.Result result) {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, Messages.success(result.summary()));
        } else {
            context.getSource().sendSuccess(
                    () -> Component.literal(result.summary()), false);
        }
    }
}
