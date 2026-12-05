package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;

import java.util.concurrent.CompletableFuture;

/** Brigadier completion for the shared pattern/mask syntax. */
public final class CommandSuggestions {
    private CommandSuggestions() {
    }

    public static CompletableFuture<Suggestions> pattern(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        final HolderLookup<Block> blocks = context.getSource().getLevel().registryAccess()
                .lookupOrThrow(Registries.BLOCK);
        final String remaining = builder.getRemaining();
        final int prefix = patternTokenStart(remaining);
        final SuggestionsBuilder offset = builder.createOffset(builder.getStart() + prefix);
        try {
            return BlockStateParser.fillSuggestions(blocks, offset, false, false);
        } catch (RuntimeException ignored) {
            return offset.buildFuture();
        }
    }

    public static CompletableFuture<Suggestions> mask(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        final HolderLookup<Block> blocks = context.getSource().getLevel().registryAccess()
                .lookupOrThrow(Registries.BLOCK);
        final String remaining = builder.getRemaining();
        final int prefix = maskTokenStart(remaining);
        final SuggestionsBuilder offset = builder.createOffset(builder.getStart() + prefix);
        offset.suggest("air");
        offset.suggest("solid");
        offset.suggest("liquid");
        offset.suggest("!air");
        offset.suggest("#minecraft:stone_bricks");
        try {
            return BlockStateParser.fillSuggestions(blocks, offset, true, true);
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
