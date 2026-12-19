package io.mikaple.crythst.creative.essential;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.message.Messages;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** ResizePlayers-style commands backed by the vanilla player scale attribute. */
public final class ResizeCommands {
    private ResizeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("resize")
                .requires(CommandSupport.requirement(source -> source.getEntity() instanceof ServerPlayer
                        && CreativePermissions.allowed(source.getPlayer(), CreativePermissions.RESIZE)))
                .then(Commands.argument("scale", DoubleArgument.doubleArg(PlayerScale.MIN, PlayerScale.MAX))
                        .executes(ResizeCommands::resizeSelf)
                        .then(Commands.literal("all")
                                .requires(CommandSupport.requirement(ResizeCommands::canManage))
                                .executes(ResizeCommands::resizeAll))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(CommandSupport.requirement(ResizeCommands::canManage))
                                .executes(ResizeCommands::resizeOther))));
        dispatcher.register(Commands.literal("resizeplayers")
                .executes(ResizeCommands::help)
                .then(Commands.literal("help").executes(ResizeCommands::help))
                .then(Commands.literal("info")
                        .executes(ResizeCommands::infoSelf)
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(CommandSupport.requirement(ResizeCommands::canManage))
                                .executes(ResizeCommands::infoOther))));
    }

    private static boolean canManage(CommandSourceStack source) {
        return CreativePermissions.allowed(source, CreativePermissions.ESSENTIAL_ADMIN);
    }

    private static int resizeSelf(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final double scale = DoubleArgument.getDouble(context, "scale");
        return apply(player, player, scale);
    }

    private static int resizeOther(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        final double scale = DoubleArgument.getDouble(context, "scale");
        return apply(player, target, scale);
    }

    private static int resizeAll(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final double scale = DoubleArgument.getDouble(context, "scale");
        int count = 0;
        for (ServerPlayer target : player.level().getServer().getPlayerList().getPlayers()) {
            if (PlayerScale.apply(target, scale, true)) {
                count++;
                if (target != player) {
                    Messages.send(target, Messages.info("Your size was set to "
                            + format(scale)));
                }
            }
        }
        Messages.send(player, Messages.success("Resized " + count + " player(s) to "
                + format(scale)));
        return count;
    }

    private static int apply(ServerPlayer actor, ServerPlayer target, double scale) {
        if (!PlayerScale.apply(target, scale, true)) {
            Messages.send(actor, Messages.error("Could not change scale for "
                    + target.getScoreboardName()));
            return 0;
        }
        Messages.send(actor, Messages.success((target == actor ? "Your" : target.getScoreboardName() + "'s")
                + " size set to " + format(scale)));
        if (target != actor) {
            Messages.send(target, Messages.info("Your size was set to " + format(scale)));
        }
        return 1;
    }

    private static int infoSelf(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        sendInfo(player, player);
        return 1;
    }

    private static int infoOther(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = CommandSupport.player(context);
        final ServerPlayer target = EntityArgument.getPlayer(context, "player");
        sendInfo(player, target);
        return 1;
    }

    private static void sendInfo(ServerPlayer viewer, ServerPlayer target) {
        Messages.send(viewer, Messages.info(target.getScoreboardName()
                + ": scale=" + format(PlayerScale.current(target))
                + " height=" + format(target.getBbHeight())
                + " blockReach=" + format(target.getAttributeValue(
                        net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE))
                + " entityReach=" + format(target.getAttributeValue(
                        net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE))));
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        final Component text = Component.literal("""
                /resize <scale>                  set your scale (0.5 - 5.0)
                /resize <scale> <player>         set another player's scale
                /resize <scale> all              set every online player's scale
                /resizeplayers info [player]     show current scale and ranges
                Uses Minecraft's vanilla scale attribute; no Pehkui required.
                """);
        final ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            Messages.send(player, text);
        } else {
            context.getSource().sendSuccess(() -> text, false);
        }
        return 1;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
