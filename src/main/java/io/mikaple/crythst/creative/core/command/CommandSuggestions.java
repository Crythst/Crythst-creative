package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.MinecraftServer;

import java.util.concurrent.CompletableFuture;

/**
 * Server-side completion for the shared pattern/mask syntax and other dynamic
 * Creative arguments.
 *
 * <p>26.4 command trees serialize suggestion providers; plain Brigadier
 * lambdas are not serializable and break vanilla clients. These helpers wrap
 * dynamic server lookups as {@code minecraft:ask_server} server-only
 * suggestions, keeping the command tree fully vanilla.</p>
 */
public final class CommandSuggestions {
    @FunctionalInterface
    public interface ServerGenerator {
        CompletableFuture<Suggestions> generate(MinecraftServer server,
                                                 CommandContext<? extends SuggestionContext> context,
                                                 SuggestionsBuilder builder)
                throws CommandSyntaxException;
    }

    private CommandSuggestions() {
    }

    /** Wraps a server-side completion in a vanilla-serializable provider. */
    public static SuggestionProvider<CommandSourceStack> serverOnly(ServerGenerator generator) {
        return SuggestionProviders.serverOnly(new ServerOnlyCustomSuggestion() {
            @Override
            public CompletableFuture<Suggestions> generate(MinecraftServer server,
                                                           CommandContext<? extends SuggestionContext> context,
                                                           SuggestionsBuilder builder)
                    throws CommandSyntaxException {
                return generator.generate(server, context, builder);
            }
        });
    }

    public static CompletableFuture<Suggestions> pattern(
            MinecraftServer server,
            CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder)
            throws CommandSyntaxException {
        final String remaining = builder.getRemaining();
        final int prefix = patternTokenStart(remaining);
        final SuggestionsBuilder offset = builder.createOffset(builder.getStart() + prefix);
        try {
            return BlockStateParser.fillSuggestions(context, offset, false, false);
        } catch (RuntimeException ignored) {
            return offset.buildFuture();
        }
    }

    public static CompletableFuture<Suggestions> mask(
            MinecraftServer server,
            CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder)
            throws CommandSyntaxException {
        final String remaining = builder.getRemaining();
        final int prefix = maskTokenStart(remaining);
        final SuggestionsBuilder offset = builder.createOffset(builder.getStart() + prefix);
        offset.suggest("air");
        offset.suggest("solid");
        offset.suggest("liquid");
        offset.suggest("!air");
        offset.suggest("#minecraft:stone_bricks");
        try {
            return BlockStateParser.fillSuggestions(context, offset, true, true);
        } catch (RuntimeException ignored) {
            return offset.buildFuture();
        }
    }

    /** Offset after the last top-level comma and optional weight prefix. */
    private static int patternTokenStart(String remaining) {
        int depth = 0;
        int lastComma = -1;
        int lastPercent = -1;
        for (int i = 0; i < remaining.length(); i++) {
            final char c = remaining.charAt(i);
            if (c == '[' || c == '{' || c == '(') {
                depth++;
            } else if (c == ']' || c == '}' || c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (c == ',' && depth == 0) {
                lastComma = i;
                lastPercent = -1;
            } else if (c == '%' && depth == 0) {
                lastPercent = i;
            }
        }
        if (lastPercent > lastComma) {
            return lastPercent + 1;
        }
        return lastComma + 1;
    }

    /** Offset after the last mask operator. */
    private static int maskTokenStart(String remaining) {
        int depth = 0;
        int last = -1;
        for (int i = 0; i < remaining.length(); i++) {
            final char c = remaining.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0 && (c == '!' || c == '&' || c == '|' || c == ',')) {
                last = i;
            }
        }
        return last + 1;
    }
}
