package io.mikaple.crythst.creative.ezedits;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.command.CreativeTokenArgument;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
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
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Core ezEdits commands implemented on top of the shared selection/edit engine. */
public final class EzEditsCommands {
    private EzEditsCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final var root = Commands.literal("//ez")
                .requires(source -> CreativePermissions.allowed(source,
                        CreativePermissions.EZEDITS)
                        && CreativeDimensions.isEnabled(source.getLevel()))
                .executes(EzEditsCommands::help)
                .then(Commands.literal("smooth")
                        .executes(context -> smooth(context, 1))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 4))
                                .executes(context -> smooth(context,
                                        IntegerArgumentType.getInteger(context, "radius")))))
                .then(Commands.literal("noise")
                        .then(Commands.argument("pattern", CreativeTokenArgument.token())
                                .executes(EzEditsCommands::noise)));
        final var node = dispatcher.register(root);
        for (String alias : List.of("ezedits", "ez")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(source -> CreativePermissions.allowed(source,
                            CreativePermissions.EZEDITS))
                    .redirect(node));
        }
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                ezEdits subset:
                //ezsmooth [radius]     smooth the selected terrain
                //eznoise <pattern>      fill the selection with a random pattern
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
