package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionProviderCheck;

import java.util.List;
import java.util.function.Predicate;

/**
 * Vanilla commands whose bare roots are handled by Crythst Creative.
 *
 * <p>Their vanilla nodes keep their original OP requirements in the parse
 * tree, so they are still available through the explicit {@code minecraft:}
 * namespace (for example {@code /minecraft:weather}). The per-player
 * suggestion tree additionally exposes the player-facing bare replacements
 * through {@link CommandTreeAugmenter} without weakening parse permissions.</p>
 */
public final class ReplacedVanillaCommands {
    private static final List<String> ALIASED_ROOTS = List.of(
            "gamemode", "weather", "time", "tp", "teleport", "msg", "tell", "w");

    private ReplacedVanillaCommands() {
    }

    /** Registers {@code minecraft:<root>} aliases that jump to the vanilla command. */
    public static void registerAliases(CommandDispatcher<CommandSourceStack> dispatcher) {
        final RootCommandNode<CommandSourceStack> root = dispatcher.getRoot();
        for (String rootName : ALIASED_ROOTS) {
            final String aliasName = "minecraft:" + rootName;
            if (root.getChild(aliasName) != null) {
                continue;
            }
            final CommandNode<CommandSourceStack> target = root.getChild(rootName);
            if (target == null) {
                continue;
            }
            final CommandNode<CommandSourceStack> finalTarget =
                    target.getRedirect() != null ? target.getRedirect() : target;
            final LiteralArgumentBuilder<CommandSourceStack> alias = Commands.literal(aliasName);
            final Predicate<CommandSourceStack> requirement = target.getRequirement();
            if (requirement instanceof PermissionProviderCheck<?>) {
                alias.requires(requirement);
            }
            alias.redirect(finalTarget);
            dispatcher.register(alias);
        }
    }

    /** Whether a root vanilla node should be sent to this player's command tree. */
    public static boolean visibleInTree(String rootName, SuggestionContext source) {
        if (!(source.entity() instanceof ServerPlayer player)) {
            return false;
        }
        return visibleRoot(rootName, true,
                CreativePermissions.allowed(player, CreativePermissions.GAMEMODE),
                CreativeConfigs.get().openWeatherTimeCommands);
    }

    static boolean visibleRoot(String rootName, boolean isPlayer,
                               boolean gamemodeAllowed, boolean openWeatherTimeCommands) {
        if (!isPlayer || rootName == null) {
            return false;
        }
        return switch (rootName) {
            case "gamemode" -> gamemodeAllowed;
            case "weather", "time" -> openWeatherTimeCommands;
            // The bare /tp command is replaced by TeleportCommands with its own
            // tree; the vanilla /teleport redirect must not be sent to clients.
            case "tp" -> false;
            default -> false;
        };
    }
}
