package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Set;

/** Extra Essentials-style utility commands implemented directly. */
public final class ExtraUtilityCommands {
    private ExtraUtilityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("god")
                .executes(context -> toggleGod(context, null))
                .then(Commands.literal("on").executes(context -> setGod(context, null, true)))
                .then(Commands.literal("off").executes(context -> setGod(context, null, false)))
                .then(Commands.argument("player", StringArgument.word())
                        .requires(CommandSupport.requirement(ExtraUtilityCommands::isAdmin))
                        .suggests(io.mikaple.crythst.creative.core.command.CommandSuggestions.serverOnly(
                                (server, context, builder) -> {
                                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                                        builder.suggest(player.getScoreboardName());
                                    }
                                    return builder.buildFuture();
                                }))
                        .executes(context -> toggleGod(context,
                                StringArgument.getString(context, "player")))));
        dispatcher.register(Commands.literal("keepinv")
                .executes(ExtraUtilityCommands::toggleKeepInv)
                .then(Commands.literal("on").executes(context -> setKeepInv(context, true)))
                .then(Commands.literal("off").executes(context -> setKeepInv(context, false))));

        dispatcher.register(Commands.literal("tpo")
                .requires(CommandSupport.requirement(ExtraUtilityCommands::isAdmin))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ExtraUtilityCommands::tpo)));
        dispatcher.register(Commands.literal("tphere")
                .requires(CommandSupport.requirement(ExtraUtilityCommands::isAdmin))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ExtraUtilityCommands::tphere)));
        dispatcher.register(Commands.literal("tpall")
                .requires(CommandSupport.requirement(ExtraUtilityCommands::isAdmin))
                .executes(ExtraUtilityCommands::tpall));
        dispatcher.register(Commands.literal("top")
                .executes(ExtraUtilityCommands::top));
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return CreativePermissions.allowed(source, CreativePermissions.ESSENTIAL_ADMIN);
    }

    private static int toggleGod(CommandContext<CommandSourceStack> context, String targetName)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = targetName == null ? player : online(player, targetName);
        final boolean enabled = EssentialRuntime.toggleGod(target);
        Messages.send(player, enabled
                ? Messages.success("God mode enabled for " + target.getScoreboardName())
                : Messages.info("God mode disabled for " + target.getScoreboardName()));
        if (target != player) {
            Messages.send(target, enabled
                    ? Messages.success("God mode enabled")
                    : Messages.info("God mode disabled"));
        }
        return 1;
    }

    private static int setGod(CommandContext<CommandSourceStack> context, String targetName,
                              boolean enabled) throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = targetName == null ? player : online(player, targetName);
        EssentialRuntime.setGod(target, enabled);
        Messages.send(player, enabled
                ? Messages.success("God mode enabled for " + target.getScoreboardName())
                : Messages.info("God mode disabled for " + target.getScoreboardName()));
        if (target != player) {
            Messages.send(target, enabled
                    ? Messages.success("God mode enabled")
                    : Messages.info("God mode disabled"));
        }
        return 1;
    }

    private static int toggleKeepInv(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final boolean enabled = !EssentialStore.keepInventory(player.getUUID().toString());
        return setKeepInv(context, enabled);
    }

    private static int setKeepInv(CommandContext<CommandSourceStack> context, boolean enabled)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        EssentialStore.setKeepInventory(player.getUUID().toString(), enabled);
        Messages.send(player, enabled
                ? Messages.success("Keep inventory enabled")
                : Messages.info("Keep inventory disabled"));
        return 1;
    }

    private static int tpo(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (!EssentialRuntime.teleport(player, EssentialStore.StoredLocation.of(target))) {
            Messages.send(player, Messages.error("Could not teleport"));
            return 0;
        }
        Messages.send(player, Messages.success("Teleported to " + target.getScoreboardName()));
        return 1;
    }

    private static int tphere(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (target == player) {
            Messages.send(player, Messages.error("You cannot teleport yourself to yourself"));
            return 0;
        }
        if (!EssentialRuntime.teleport(target, EssentialStore.StoredLocation.of(player))) {
            Messages.send(player, Messages.error("Could not teleport "
                    + target.getScoreboardName()));
            return 0;
        }
        Messages.send(player, Messages.success("Teleported " + target.getScoreboardName()
                + " to you"));
        Messages.send(target, Messages.info("You were teleported to "
                + player.getScoreboardName()));
        return 1;
    }

    private static int tpall(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final EssentialStore.StoredLocation location = EssentialStore.StoredLocation.of(player);
        int count = 0;
        for (ServerPlayer target : player.level().getServer().getPlayerList().getPlayers()) {
            if (target == player) {
                continue;
            }
            if (EssentialRuntime.teleport(target, location)) {
                count++;
                Messages.send(target, Messages.info("You were teleported to "
                        + player.getScoreboardName()));
            }
        }
        Messages.send(player, Messages.success("Teleported " + count + " player(s) to you"));
        return count;
    }

    private static int top(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final int x = player.blockPosition().getX();
        final int z = player.blockPosition().getZ();
        final int y = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= player.level().getMinY()) {
            Messages.send(player, Messages.error("No safe position above you"));
            return 0;
        }
        EssentialRuntime.recordBack(player);
        player.teleportTo(player.level(), x + 0.5, y, z + 0.5, Set.of(),
                player.getYRot(), player.getXRot(), false);
        Messages.send(player, Messages.success("Teleported to the surface"));
        return 1;
    }

    private static ServerPlayer online(ServerPlayer source, String name)
            throws CommandSyntaxException {
        final ServerPlayer target = source.level().getServer().getPlayerList()
                .getPlayerByName(name);
        if (target == null) {
            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    net.minecraft.network.chat.Component.literal("Player not online: " + name))
                    .create();
        }
        return target;
    }
}
