package io.mikaple.crythst.creative.favs;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.brush.BrushRegistry;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CommandSuggestions;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.plot.PlotProtection;
import io.mikaple.crythst.creative.worldedit.Clipboard;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
    private static final List<String> TREE_TYPES = List.of(
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "cherry", "mangrove", "pale_oak");

    private FavsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerCommand(dispatcher, "v", FavsCommands::setPattern, CommandSuggestions.serverOnly(CommandSuggestions::pattern),
                "voxel", "vi", "voxelink");
        registerCommand(dispatcher, "vr", FavsCommands::setReplaceMask, CommandSuggestions.serverOnly(CommandSuggestions::mask),
                "voxelreplace", "vir", "voxelinkreplace");
        registerCommand(dispatcher, "vh", FavsCommands::setHeight, null, "voxelheight");
        registerCommand(dispatcher, "vc", FavsCommands::setCenter, null, "voxelcenter");
        registerCommand(dispatcher, "vl", FavsCommands::setList, CommandSuggestions.serverOnly(CommandSuggestions::mask),
                "voxellist");
        registerCommand(dispatcher, "performer", FavsCommands::setPerformer, null, "perf");
        dispatcher.register(Commands.literal("d")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(FavsCommands::reset));
        dispatcher.register(Commands.literal("u")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(context -> undo(context, 1))
                .then(Commands.argument("count", net.minecraft.commands.arguments.IntegerArgument.integer(1, 100))
                        .executes(context -> undo(context,
                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "count")))));
        final var vsNode = dispatcher.register(Commands.literal("vs")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(FavsCommands::info)
                .then(Commands.literal("info").executes(FavsCommands::info))
                .then(Commands.literal("brushes").executes(FavsCommands::brushes))
                .then(Commands.literal("perf").executes(FavsCommands::info))
                .then(Commands.literal("help").executes(FavsCommands::help))
                .then(Commands.literal("clone")
                        .executes(context -> cloneSelection(context, true))
                        .then(Commands.literal("air")
                                .executes(context -> cloneSelection(context, true)))
                        .then(Commands.literal("solid")
                                .executes(context -> cloneSelection(context, false))))
                .then(Commands.literal("stencil")
                        .executes(context -> cloneSelection(context, false)))
                .then(Commands.literal("tree")
                        .executes(context -> tree(context, "oak"))
                        .then(Commands.argument("type", net.minecraft.commands.arguments.StringArgument.word())
                                .suggests(CommandSuggestions.serverOnly((server, context, builder) -> {
                                    for (String type : TREE_TYPES) {
                                        builder.suggest(type);
                                    }
                                    return builder.buildFuture();
                                }))
                                .executes(context -> tree(context,
                                        net.minecraft.commands.arguments.StringArgument.getString(context, "type")))))
                .then(Commands.literal("entity")
                        .then(Commands.argument("type", net.minecraft.commands.arguments.StringArgument.word())
                                .executes(context -> entity(context,
                                        net.minecraft.commands.arguments.StringArgument.getString(context, "type"), 1))
                                .then(Commands.argument("count", net.minecraft.commands.arguments.IntegerArgument.integer(1, 64))
                                        .executes(context -> entity(context,
                                                net.minecraft.commands.arguments.StringArgument.getString(context, "type"),
                                                net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "count")))))));
        for (String voxelAlias : java.util.List.of("voxelsniper", "voxel")) {
            final var alias = Commands.literal(voxelAlias)
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.BRUSH)
                            && CreativeDimensions.isEnabled(source.getLevel())))
                    .redirect(vsNode);
            if (vsNode.getCommand() != null) {
                alias.executes(vsNode.getCommand());
            }
            dispatcher.register(alias);
        }
        dispatcher.register(Commands.literal("favs")
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .executes(FavsCommands::info));
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher,
                                        String name, CommandBody body,
                                        com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> suggestions,
                                        String... aliases) {
        final var value = Commands.argument("value", net.minecraft.commands.arguments.StringArgument.greedyString());
        if (suggestions != null) {
            value.suggests(suggestions);
        }
        value.executes(context -> body.run(context,
                net.minecraft.commands.arguments.StringArgument.getString(context, "value")));
        final LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(name)
                .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                        CreativePermissions.BRUSH)
                        && CreativeDimensions.isEnabled(source.getLevel())))
                .then(value);
        final var node = dispatcher.register(builder);
        for (String alias : aliases) {
            dispatcher.register(Commands.literal(alias)
                    .requires(CommandSupport.requirement(source -> CreativePermissions.allowed(source,
                            CreativePermissions.BRUSH)
                            && CreativeDimensions.isEnabled(source.getLevel())))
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

    /**
     * Clipboard clone/stencil. Clone includes air so the pasted volume is an
     * exact copy; stencil skips air so it can be stamped over existing terrain.
     */
    private static int cloneSelection(CommandContext<CommandSourceStack> context,
                                      boolean includeAir) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final Selection selection = CommandSupport.selection(context);
        if (selection.volume() > 1_000_000L) {
            Messages.send(player, Messages.error(
                    "Selection is too large for a clipboard operation (max 1000000 blocks)"));
            return 0;
        }
        final ServerLevel level = CommandSupport.level(context);
        final CreativeSession session = CommandSupport.session(context);
        final RegionSnapshot snapshot = RegionSnapshot.capture(level, selection.bounds(), true);
        final Clipboard clipboard = new Clipboard(level.dimension(), snapshot, selection.min());
        session.setClipboard(clipboard);
        final List<BlockChange> changes = clipboard.pasteChanges(player.blockPosition(), includeAir);
        final EditEngine.Result result = EditEngine.applyChanges(session, level, changes,
                changes.size(), 0, false, includeAir ? "vs clone" : "vs stencil");
        Messages.send(player, Messages.success((includeAir ? "Cloned " : "Stencilled ")
                + selection.describe() + "; " + result.summary()));
        return 1;
    }

    private static int tree(CommandContext<CommandSourceStack> context, String requestedType)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = CommandSupport.level(context);
        final CreativeSession session = CommandSupport.session(context);
        final String type = requestedType.toLowerCase(Locale.ROOT).replace('-', '_');
        final TreeMaterials materials = treeMaterials(type);
        if (materials == null) {
            Messages.send(player, Messages.error("Unknown tree type: " + requestedType));
            return 0;
        }
        final BlockPos base = targetPosition(player);
        final int height = 5 + level.getRandom().nextInt(3)
                + (type.equals("jungle") ? 2 : 0);
        final List<BlockChange> changes = new ArrayList<>();
        final BlockState log = materials.log().defaultBlockState();
        final BlockState leaves = materials.leaves().defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, true);
        for (int i = 0; i < height; i++) {
            final BlockPos pos = base.offset(0, i, 0);
            if (!PlotProtection.canModifyBlock(player, level, pos)) {
                continue;
            }
            final BlockState current = level.getBlockState(pos);
            if (canReplaceForTree(current, materials)) {
                changes.add(new BlockChange(pos, log, null, current));
            }
        }
        final int canopyBase = height - 2;
        if (materials.conical()) {
            for (int layer = 0; layer < 4; layer++) {
                final int radius = Math.max(0, 3 - layer);
                final int y = base.getY() + canopyBase - layer;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) == radius && Math.abs(dz) == radius
                                && radius > 0) {
                            continue;
                        }
                        addLeaf(level, player, changes, materials, leaves,
                                new BlockPos(base.getX() + dx, y, base.getZ() + dz));
                    }
                }
            }
        } else {
            final int radius = 2;
            for (int dy = -1; dy <= 3; dy++) {
                final int layerRadius = dy >= 2 ? radius - 1 : radius;
                for (int dx = -layerRadius; dx <= layerRadius; dx++) {
                    for (int dz = -layerRadius; dz <= layerRadius; dz++) {
                        if (dx * dx + dz * dz > layerRadius * layerRadius + 1) {
                            continue;
                        }
                        if (dy == 3 && Math.abs(dx) + Math.abs(dz) > 1) {
                            continue;
                        }
                        addLeaf(level, player, changes, materials, leaves,
                                new BlockPos(base.getX() + dx,
                                        base.getY() + canopyBase + dy,
                                        base.getZ() + dz));
                    }
                }
            }
        }
        final EditEngine.Result result = EditEngine.applyChanges(session, level, changes,
                changes.size(), 0, false, "vs tree " + type);
        Messages.send(player, Messages.success("Placed " + type + " tree at "
                + base.toShortString() + "; " + result.summary()));
        return 1;
    }

    private static void addLeaf(ServerLevel level, ServerPlayer player,
                                List<BlockChange> changes, TreeMaterials materials,
                                BlockState leaves, BlockPos pos) {
        if (!PlotProtection.canModifyBlock(player, level, pos)) {
            return;
        }
        final BlockState current = level.getBlockState(pos);
        if (canReplaceForTree(current, materials)) {
            changes.add(new BlockChange(pos, leaves, null, current));
        }
    }

    private static boolean canReplaceForTree(BlockState state, TreeMaterials materials) {
        return state.isAir() || state.canBeReplaced()
                || state.getBlock() == materials.leaves()
                || state.getBlock() == materials.log();
    }

    private static int entity(CommandContext<CommandSourceStack> context, String typeName,
                              int count) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerLevel level = CommandSupport.level(context);
        final Identifier id = Identifier.tryParse(typeName.contains(":")
                ? typeName : "minecraft:" + typeName.toLowerCase(Locale.ROOT));
        if (id == null) {
            Messages.send(player, Messages.error("Invalid entity id: " + typeName));
            return 0;
        }
        final EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                .orElse(null);
        if (type == null || type == EntityTypes.PLAYER) {
            Messages.send(player, Messages.error("Unknown or unsupported entity type: "
                    + typeName));
            return 0;
        }
        final BlockPos base = targetPosition(player);
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            final BlockPos pos = base.offset((i % 3) - 1, i / 9, ((i / 3) % 3) - 1);
            if (!PlotProtection.canModifyBlock(player, level, pos)) {
                continue;
            }
            final Entity entity = type.create(level, EntitySpawnReason.COMMAND);
            if (entity == null) {
                continue;
            }
            entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    player.getYRot(), 0.0F);
            entity.setYHeadRot(player.getYRot());
            if (level.tryAddFreshEntityWithPassengers(entity)) {
                spawned++;
            }
        }
        if (spawned == 0) {
            Messages.send(player, Messages.error("No entity could be spawned there"));
            return 0;
        }
        Messages.send(player, Messages.success("Spawned " + spawned + " "
                + id + " at " + base.toShortString()));
        return spawned;
    }

    private static BlockPos targetPosition(ServerPlayer player) {
        final HitResult hit = player.pick(64.0, 0.0F, false);
        if (hit instanceof BlockHitResult blockHit) {
            return blockHit.getBlockPos().above();
        }
        return player.blockPosition();
    }

    private static TreeMaterials treeMaterials(String type) {
        return switch (type) {
            case "oak" -> new TreeMaterials(Blocks.OAK_LOG, Blocks.OAK_LEAVES, false);
            case "spruce", "pine" ->
                    new TreeMaterials(Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, true);
            case "birch" -> new TreeMaterials(Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, false);
            case "jungle" -> new TreeMaterials(Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, false);
            case "acacia" -> new TreeMaterials(Blocks.ACACIA_LOG, Blocks.ACACIA_LEAVES, false);
            case "dark_oak", "darkoak" ->
                    new TreeMaterials(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, false);
            case "cherry" -> new TreeMaterials(Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, false);
            case "mangrove" -> new TreeMaterials(Blocks.MANGROVE_LOG,
                    Blocks.MANGROVE_LEAVES, false);
            case "pale_oak", "paleoak" ->
                    new TreeMaterials(Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_LEAVES, false);
            default -> null;
        };
    }

    private record TreeMaterials(Block log, Block leaves, boolean conical) {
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

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /vs clone [air|solid] - copy the selection to the clipboard and paste it
                /vs stencil - paste only non-air clipboard blocks
                /vs tree [oak|spruce|birch|jungle|acacia|dark_oak|cherry|mangrove|pale_oak]
                /vs entity <type> [count]
                /v <pattern> | /vr <mask> | /vh <height> | /vc <center> | /vl <mask>
                /b <brush> <pattern> [radius] [height] | /u [count] | /d
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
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
