package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.mask.BlockMask;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

import java.util.Locale;
import java.util.function.Predicate;

/** Deduplicated command plumbing: player/selection/pattern/mask/permission. */
public final class CommandSupport {
    private CommandSupport() {
    }

    /**
     * Wraps a command requirement in Fabric's permission predicate wrapper so
     * Fabric command API can serialize its node permission check.
     */
    public static Predicate<CommandSourceStack> requirement(
            Predicate<CommandSourceStack> check) {
        return PermissionPredicates.custom(context -> {
            final CommandSourceStack source = context.get(PermissionContext.COMMAND_SOURCE_STACK);
            return source != null && check.test(source);
        }, false);
    }

    public static ServerPlayer player(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            throw CommandErrors.PLAYER_ONLY.create();
        }
        return player;
    }

    public static CreativeSession session(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return CreativeSessions.get(player(context));
    }

    public static ServerLevel level(CommandContext<CommandSourceStack> context) {
        return context.getSource().getLevel();
    }

    public static HolderLookup<Block> blocks(CommandContext<CommandSourceStack> context) {
        return level(context).registryAccess().lookupOrThrow(Registries.BLOCK);
    }

    public static Selection selection(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final CreativeSession session = session(context);
        final Selection selection = session.selection();
        if (selection == null) {
            throw CommandErrors.NO_SELECTION.create();
        }
        if (!selection.dimension().equals(level(context).dimension())) {
            session.setSelection(null);
            throw CommandErrors.NO_SELECTION.create();
        }
        return selection;
    }

    public static BlockPattern pattern(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        return BlockPattern.parse(CreativeTokenArgument.getToken(context, name), blocks(context));
    }

    public static BlockMask mask(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        return BlockMask.parse(CreativeTokenArgument.getToken(context, name), blocks(context));
    }

    public static void require(CommandSourceStack source, String node)
            throws CommandSyntaxException {
        if (!CreativePermissions.allowed(source, node)) {
            throw CommandErrors.NO_PERMISSION.create();
        }
    }

    public static int positive(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        final int value = net.minecraft.commands.arguments.IntegerArgument.getInteger(
                context, name);
        if (value < 0) {
            throw CommandErrors.BAD_NUMBER.create();
        }
        return value;
    }

    public static double positiveDouble(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        final double value = net.minecraft.commands.arguments.DoubleArgument.getDouble(
                context, name);
        if (!(value > 0.0) || !Double.isFinite(value)) {
            throw CommandErrors.BAD_NUMBER.create();
        }
        return value;
    }

    public static String lower(CommandContext<CommandSourceStack> context, String name) {
        return net.minecraft.commands.arguments.StringArgument.getString(context, name)
                .trim().toLowerCase(Locale.ROOT);
    }
}
