package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.suggestions.SuggestionContext;

import java.util.Map;
import java.util.function.BiPredicate;

/**
 * Builds the per-player suggestion tree like vanilla
 * {@code SuggestionBox#toPacket}, but can expose replaced vanilla roots
 * without changing the parse tree's permission requirements.
 */
public final class CommandTreeAugmenter {
    private CommandTreeAugmenter() {
    }

    public static <S> void fillUsableCommands(CommandNode<S> input,
                                              CommandNode<S> output,
                                              S source,
                                              Map<CommandNode<S>, CommandNode<S>> map) {
        fillUsableCommands(input, output, source, map,
                (node, context) -> context instanceof SuggestionContext suggestion
                        && ReplacedVanillaCommands.visibleInTree(node.getName(), suggestion));
    }

    public static <S> void fillUsableCommands(CommandNode<S> input,
                                              CommandNode<S> output,
                                              S source,
                                              Map<CommandNode<S>, CommandNode<S>> map,
                                              BiPredicate<CommandNode<S>, S> extraVisible) {
        fill(input, output, source, map, extraVisible, true);
    }

    private static <S> void fill(CommandNode<S> input,
                                 CommandNode<S> output,
                                 S source,
                                 Map<CommandNode<S>, CommandNode<S>> map,
                                 BiPredicate<CommandNode<S>, S> extraVisible,
                                 boolean topLevel) {
        for (CommandNode<S> child : input.getChildren()) {
            if (!canUse(child, source, extraVisible, topLevel)) {
                continue;
            }
            final ArgumentBuilder<S, ?> builder = child.createBuilder();
            final CommandNode<S> redirect = builder.getRedirect();
            if (redirect != null) {
                CommandNode<S> target = map.get(redirect);
                if (target == null) {
                    target = buildHiddenTarget(redirect, source, map, extraVisible);
                }
                builder.redirect(target);
            }
            final CommandNode<S> built = builder.build();
            map.put(child, built);
            output.addChild(built);
            if (!child.getChildren().isEmpty()) {
                fill(child, built, source, map, extraVisible, false);
            }
        }
    }

    /**
     * Builds a redirect target that was hidden by its vanilla permission
     * requirement (the {@code /teleport} node behind {@code /tp}). The node is
     * serialized through the redirect reference, not added as a root command.
     */
    private static <S> CommandNode<S> buildHiddenTarget(
            CommandNode<S> target, S source,
            Map<CommandNode<S>, CommandNode<S>> map,
            BiPredicate<CommandNode<S>, S> extraVisible) {
        final ArgumentBuilder<S, ?> builder = target.createBuilder();
        final CommandNode<S> redirect = builder.getRedirect();
        if (redirect != null) {
            CommandNode<S> resolved = map.get(redirect);
            if (resolved == null) {
                resolved = buildHiddenTarget(redirect, source, map, extraVisible);
            }
            builder.redirect(resolved);
        }
        final CommandNode<S> built = builder.build();
        map.put(target, built);
        if (!target.getChildren().isEmpty()) {
            fill(target, built, source, map, extraVisible, false);
        }
        return built;
    }

    private static <S> boolean canUse(CommandNode<S> node, S source,
                                      BiPredicate<CommandNode<S>, S> extraVisible,
                                      boolean topLevel) {
        if (node.canUse(source)) {
            return true;
        }
        return topLevel && extraVisible.test(node, source);
    }
}
