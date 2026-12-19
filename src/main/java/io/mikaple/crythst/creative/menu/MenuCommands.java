package io.mikaple.crythst.creative.menu;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.command.CommandSupport;
import io.mikaple.crythst.creative.core.display.LegacyText;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import java.util.List;

/** Opens the compact server menu via /menu, /cd or Shift+F. */
public final class MenuCommands {
    private MenuCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String root : List.of("menu", "cd", "playermenu")) {
            dispatcher.register(Commands.literal(root).executes(MenuCommands::openCommand));
        }
    }

    private static int openCommand(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        open(CommandSupport.player(context));
        return 1;
    }

    public static void open(ServerPlayer player) {
        if (player == null || player.isSpectator()) {
            return;
        }
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, ignored) ->
                        new ServerMenu(containerId, inventory, player),
                LegacyText.parse("&b&l✦ Crythst 快捷菜单 ✦")));
    }
}
