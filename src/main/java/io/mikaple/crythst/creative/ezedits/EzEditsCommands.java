package io.mikaple.crythst.creative.ezedits;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Core ezEdits commands implemented on top of the shared selection/edit engine. */
public final class EzEditsCommands {
    private EzEditsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var root = Commands.literal("//ez")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.EZEDITS)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(EzEditsCommands::help)
                .then(Commands.literal("smooth")
                        .executes(context -> smooth(context, 1))
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 4))
                                .executes(context -> smooth(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius")))))
                .then(Commands.literal("noise")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .executes(EzEditsCommands::noise)))
                .then(Commands.literal("inflate")
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 8))
                                .executes(context -> inflateDeflate(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius"),
                                        true))))
                .then(Commands.literal("deflate")
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 8))
                                .executes(context -> inflateDeflate(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius"),
                                        false))))
                .then(Commands.literal("noisegen")
                        .then(Commands.literal("heightmap")
                                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                        .executes(context -> noiseGen(context, 0))
                                        .then(Commands.argument("height",
                                                        net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                                .executes(context -> noiseGen(context,
                                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                                "height"))))))
                        .then(terrainNode("terrain", false))
                        .then(terrainNode("advanced", true)))
                .then(Commands.literal("surface")
                        .then(Commands.literal("rockify")
                                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                        .executes(context -> rockify(context, null))
                                        .then(Commands.argument("mask",
                                                        CreativeTokenArgument.token())
                                                .executes(context -> rockify(context,
                                                        CommandSupport.mask(context, "mask"))))))
                        .then(surfaceNode("fuzzify"))
                        .then(surfaceNode("noisify"))
                        .then(surfaceNode("voronoify")))
                .then(Commands.literal("texture")
                        .then(Commands.literal("axisgradient")
                                .then(Commands.argument("mask", CreativeTokenArgument.token())
                                        .then(Commands.argument("palette",
                                                        CreativeTokenArgument.token())
                                                .executes(context -> axisGradient(context, "y"))
                                                .then(Commands.argument("axis",
                                                                net.minecraft.commands.arguments.StringArgument.word())
                                                        .executes(context -> axisGradient(context,
                                                                net.minecraft.commands.arguments.StringArgument.getString(context,
                                                                        "axis")))))))
                        .then(textureNode("blend"))
                        .then(textureNode("ambient"))
                        .then(textureNode("blocklight"))
                        .then(textureNode("cells"))
                        .then(textureNode("curvature"))
                        .then(textureNode("noise")))
                .then(Commands.literal("cylindrify")
                        .executes(context -> cylindrify(context, 0, "y"))
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 256))
                                .executes(context -> cylindrify(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius"), "y"))
                                .then(Commands.argument("axis", net.minecraft.commands.arguments.StringArgument.word())
                                        .executes(context -> cylindrify(context,
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius"),
                                                net.minecraft.commands.arguments.StringArgument.getString(context, "axis"))))))
                .then(Commands.literal("spherify")
                        .executes(context -> spherify(context, 0))
                        .then(Commands.argument("radius", net.minecraft.commands.arguments.IntegerArgument.integer(1, 256))
                                .executes(context -> spherify(context,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "radius")))))
                .then(Commands.literal("spline")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .executes(context -> spline(context, 0, 0.0))
                                .then(Commands.argument("width",
                                                net.minecraft.commands.arguments.IntegerArgument.integer(0, 32))
                                        .executes(context -> spline(context,
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "width"),
                                                0.0))
                                        .then(Commands.argument("curve",
                                                        net.minecraft.commands.arguments.DoubleArgument.doubleArg(0.0, 2.0))
                                                .executes(context -> spline(context,
                                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                                "width"),
                                                        net.minecraft.commands.arguments.DoubleArgument.getDouble(context,
                                                                "curve")))))));
        final var node = dispatcher.register(root);
        addAlias(dispatcher, "//ezsm", node.getChild("smooth"));
        addAlias(dispatcher, "//inflate", node.getChild("inflate"));
        addAlias(dispatcher, "//deflate", node.getChild("deflate"));
        addAlias(dispatcher, "//ng", node.getChild("noisegen"));
        addAlias(dispatcher, "//eznoisegen", node.getChild("noisegen"));
        addAlias(dispatcher, "//ezsurface", node.getChild("surface"));
        addAlias(dispatcher, "//ezsu", node.getChild("surface"));
        addAlias(dispatcher, "//eztexture", node.getChild("texture"));
        addAlias(dispatcher, "//ezt", node.getChild("texture"));
        addAlias(dispatcher, "//ezcylindrify", node.getChild("cylindrify"));
        addAlias(dispatcher, "//cylindrify", node.getChild("cylindrify"));
        addAlias(dispatcher, "//ezspherify", node.getChild("spherify"));
        addAlias(dispatcher, "//spherify", node.getChild("spherify"));
        addAlias(dispatcher, "//ezspline", node.getChild("spline"));
        addAlias(dispatcher, "//ezstroke", node.getChild("spline"));
        addAlias(dispatcher, "//ezline", node.getChild("spline"));
        final var brush = dispatcher.getRoot().getChild("brush");
        if (brush != null) {
            addAlias(dispatcher, "//ezbrush", brush);
            addAlias(dispatcher, "//ezbr", brush);
        }
        for (String alias : List.of("ezedits", "ez")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.EZEDITS)))
                    .redirect(node));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> textureNode(String mode) {
        return Commands.literal(mode)
                .then(Commands.argument("mask", CreativeTokenArgument.token())
                        .then(Commands.argument("palette", CreativeTokenArgument.token())
                                .executes(context -> texture(context, mode, 0))
                                .then(Commands.argument("scale",
                                                net.minecraft.commands.arguments.IntegerArgument.integer(1, 64))
                                        .executes(context -> texture(context, mode,
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                        "scale"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> surfaceNode(String mode) {
        return Commands.literal(mode)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .executes(context -> surface(context, mode, BlockMask.always(), 0))
                        .then(Commands.argument("mask", CreativeTokenArgument.token())
                                .executes(context -> surface(context, mode,
                                        CommandSupport.mask(context, "mask"), 0))
                                .then(Commands.argument("scale",
                                                net.minecraft.commands.arguments.IntegerArgument.integer(1, 100))
                                        .executes(context -> surface(context, mode,
                                                CommandSupport.mask(context, "mask"),
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                        "scale"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> terrainNode(String name,
                                                                         boolean advanced) {
        return Commands.literal(name)
                .then(Commands.argument("pattern", CreativeTokenArgument.token())
                        .executes(context -> terrain(context, advanced, 0, 0))
                        .then(Commands.argument("height", net.minecraft.commands.arguments.IntegerArgument.integer(1))
                                .executes(context -> terrain(context, advanced,
                                        net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "height"), 0))
                                .then(Commands.argument("scale",
                                                net.minecraft.commands.arguments.IntegerArgument.integer(1, 64))
                                        .executes(context -> terrain(context, advanced,
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                        "height"),
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context,
                                                        "scale"))))));
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                ezEdits subset:
                //ezsmooth [radius]     smooth the selected terrain
                //eznoise <pattern>      fill the selection with a random pattern
                //ezinflate|ezdeflate <radius>
                //eznoisegen heightmap <pattern> [height]
                //eznoisegen terrain|advanced <pattern> [height] [scale]
                //ezsurface rockify <pattern> [mask]
                //ezsurface fuzzify|noisify|voronoify <pattern> [mask] [scale/chance]
                //eztexture axisgradient <mask> <palette> [x|y|z]
                //eztexture blend|ambient|blocklight|cells|curvature|noise <mask> <palette> [scale]
                //ezcylindrify [radius] [x|y|z] / //spherify [radius]
                //ezspline <pattern> [width] [curve]
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static int smooth(CommandContext<CommandSourceStack> context, int radius)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = player.level();
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    visited++;
                    if (state.isAir()) {
                        continue;
                    }
                    final Map<BlockState, Integer> counts = new HashMap<>();
                    for (int dy = -radius; dy <= radius; dy++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            for (int dx = -radius; dx <= radius; dx++) {
                                final BlockState neighbor = level.getBlockState(
                                        pos.offset(dx, dy, dz));
                                if (!neighbor.isAir()) {
                                    counts.merge(neighbor, 1, Integer::sum);
                                }
                            }
                        }
                    }
                    final BlockState best = counts.entrySet().stream()
                            .max(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey).orElse(state);
                    if (!best.equals(state)) {
                        changes.add(new BlockChange(pos, best, null, state));
                    }
                }
            }
        }
        return apply(context, level, changes, visited, "ezsmooth");
    }

    private static int noise(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final List<BlockPos> positions = new ArrayList<>();
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), player.level(), positions, pattern, null,
                1_000_000, "eznoise");
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static void addAlias(CommandDispatcher<CommandSourceStack> dispatcher,
                                 String alias,
                                 com.mojang.brigadier.tree.CommandNode<CommandSourceStack> target) {
        if (target == null) {
            return;
        }
        final var builder = Commands.literal(alias).redirect(target);
        if (target.getCommand() != null) {
            builder.executes(target.getCommand());
        }
        dispatcher.register(builder);
    }

    private static int inflateDeflate(CommandContext<CommandSourceStack> context, int radius,
                                      boolean inflate) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final ServerLevel level = player.level();
        final List<BlockPos> positions = new ArrayList<>();
        final Set<BlockPos> seen = new java.util.HashSet<>();
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = level.getBlockState(pos);
                    if (inflate) {
                        if (state.isAir()) {
                            continue;
                        }
                        for (int dy = -radius; dy <= radius; dy++) {
                            for (int dz = -radius; dz <= radius; dz++) {
                                for (int dx = -radius; dx <= radius; dx++) {
                                    final BlockPos target = pos.offset(dx, dy, dz);
                                    if (selection.contains(target)
                                            && level.getBlockState(target).isAir()
                                            && seen.add(target)) {
                                        positions.add(target);
                                    }
                                }
                            }
                        }
                    } else if (!state.isAir() && hasAirNeighbor(level, pos, radius)) {
                        if (seen.add(pos)) {
                            positions.add(pos);
                        }
                    }
                }
            }
        }
        if (inflate) {
            final BlockPattern pattern = BlockPattern.parse(
                    "minecraft:stone", CommandSupport.blocks(context));
            // Reuse the nearest non-air block state by sampling the selection edge.
            final BlockState fill = firstSolid(level, selection);
            final BlockPattern effective = fill == null ? pattern : BlockPattern.of(fill);
            final EditEngine.Result result = EditEngine.applyPositions(
                    CommandSupport.session(context), level, positions, effective, null,
                    1_000_000, "ezinflate");
            Messages.send(player, Messages.success(result.summary()));
        } else {
            final EditEngine.Result result = EditEngine.applyPositions(
                    CommandSupport.session(context), level, positions,
                    BlockPattern.of(Blocks.AIR.defaultBlockState()),
                    null, 1_000_000, "ezdeflate");
            Messages.send(player, Messages.success(result.summary()));
        }
        return 1;
    }

    private static boolean hasAirNeighbor(ServerLevel level, BlockPos pos, int radius) {
        final int r = Math.max(1, radius);
        return level.getBlockState(pos.above(r)).isAir()
                || level.getBlockState(pos.below(r)).isAir()
                || level.getBlockState(pos.north(r)).isAir()
                || level.getBlockState(pos.south(r)).isAir()
                || level.getBlockState(pos.east(r)).isAir()
                || level.getBlockState(pos.west(r)).isAir();
    }

    private static BlockState firstSolid(ServerLevel level, Selection selection) {
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    if (!state.isAir()) {
                        return state;
                    }
                }
            }
        }
        return null;
    }

    private static int noiseGen(CommandContext<CommandSourceStack> context, int height)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final List<BlockPos> positions = new ArrayList<>();
        final int base = selection.minY();
        final int max = height > 0 ? Math.min(selection.maxY(), base + height) : selection.maxY();
        for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
            for (int x = selection.minX(); x <= selection.maxX(); x++) {
                final double wave = (Math.sin(x * 0.35) + Math.cos(z * 0.35) + 2.0) / 4.0;
                final int top = base + (int) Math.round((max - base) * wave);
                for (int y = base; y <= top; y++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyPositions(
                CommandSupport.session(context), levelOf(player), positions, pattern, null,
                1_000_000, "eznoisegen");
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int terrain(CommandContext<CommandSourceStack> context, boolean advanced,
                               int height, int scale) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final EditEngine.Result result = EzNoiseGen.terrain(CommandSupport.session(context),
                player.level(), selection, pattern, height, scale, advanced);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int texture(CommandContext<CommandSourceStack> context, String mode,
                               int option) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockMask mask = CommandSupport.mask(context, "mask");
        final BlockPattern palette = CommandSupport.pattern(context, "palette");
        final EditEngine.Result result = EzTextures.apply(CommandSupport.session(context),
                player.level(), selection, mode, mask, palette, option);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int surface(CommandContext<CommandSourceStack> context, String mode,
                               BlockMask mask, int option) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = CommandSupport.pattern(context, "pattern");
        final EditEngine.Result result = EzSurfaces.apply(CommandSupport.session(context),
                player.level(), selection, mode, pattern, mask, option);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int cylindrify(CommandContext<CommandSourceStack> context, int radius,
                                  String axis) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final EditEngine.Result result = EzDeform.cylindrify(CommandSupport.session(context),
                player.level(), selection, radius, axis);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int spherify(CommandContext<CommandSourceStack> context, int radius)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final EditEngine.Result result = EzDeform.spherify(CommandSupport.session(context),
                player.level(), selection, radius);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int spline(CommandContext<CommandSourceStack> context, int width,
                              double curve) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final EditEngine.Result result = EzSpline.apply(CommandSupport.session(context),
                player.level(), selection, pattern, width, curve);
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int axisGradient(CommandContext<CommandSourceStack> context, String axis)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockMask mask = BlockMask.parse(
                CreativeTokenArgument.getToken(context, "mask"), CommandSupport.blocks(context));
        final BlockPattern palette = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "palette"), CommandSupport.blocks(context));
        if (palette.entries().isEmpty()) {
            return 0;
        }
        final String direction = axis.toLowerCase(Locale.ROOT);
        final int min = switch (direction) {
            case "x" -> selection.minX();
            case "z" -> selection.minZ();
            default -> selection.minY();
        };
        final int max = switch (direction) {
            case "x" -> selection.maxX();
            case "z" -> selection.maxZ();
            default -> selection.maxY();
        };
        final int span = Math.max(1, max - min);
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = player.level().getBlockState(pos);
                    visited++;
                    if (!mask.test(BlockMask.lookup(player.level()), pos, state)) {
                        continue;
                    }
                    final int value = switch (direction) {
                        case "x" -> x;
                        case "z" -> z;
                        default -> y;
                    };
                    final double t = (double) (value - min) / span;
                    final int index = Math.min(palette.entries().size() - 1,
                            Math.max(0, (int) Math.floor(t * palette.entries().size())));
                    final BlockState target = palette.entries().get(index).state();
                    if (!target.equals(state)) {
                        changes.add(new BlockChange(pos, target, null, state));
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), player.level(), changes, visited, 0, false,
                "eztexture axisgradient");
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static int rockify(CommandContext<CommandSourceStack> context, BlockMask mask)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        final BlockPattern pattern = BlockPattern.parse(
                CreativeTokenArgument.getToken(context, "pattern"), CommandSupport.blocks(context));
        final BlockMask effective = mask == null ? BlockMask.always() : mask;
        final BlockMask.BlockLookup lookup = BlockMask.lookup(player.level());
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        for (int y = selection.minY(); y <= selection.maxY(); y++) {
            for (int z = selection.minZ(); z <= selection.maxZ(); z++) {
                for (int x = selection.minX(); x <= selection.maxX(); x++) {
                    final BlockPos pos = new BlockPos(x, y, z);
                    final BlockState state = player.level().getBlockState(pos);
                    visited++;
                    if (!effective.test(lookup, pos, state)) {
                        continue;
                    }
                    if (state.isAir() || !player.level().getBlockState(pos.above()).isAir()) {
                        continue;
                    }
                    if (player.level().getRandom().nextDouble() < 0.45) {
                        changes.add(new BlockChange(pos,
                                Blocks.AIR.defaultBlockState(), null, state));
                    } else if (player.level().getRandom().nextDouble() < 0.5) {
                        changes.add(new BlockChange(pos.above(),
                                pattern.next(player.level().getRandom()), null,
                                player.level().getBlockState(pos.above())));
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), player.level(), changes, visited, 0, false,
                "ezsurface rockify");
        Messages.send(player, Messages.success(result.summary()));
        return 1;
    }

    private static ServerLevel levelOf(ServerPlayer player) {
        return player.level();
    }

    private static int apply(CommandContext<CommandSourceStack> context, ServerLevel level,
                             List<BlockChange> changes, long visited, String description)
            throws CommandSyntaxException {
        final EditEngine.Result result = EditEngine.applyChanges(
                CommandSupport.session(context), level, changes, visited, 0, false,
                "ezedits " + description);
        Messages.send(CommandSupport.player(context), Messages.success(result.summary()));
        return 1;
    }
}
