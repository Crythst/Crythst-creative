package io.mikaple.crythst.creative.core.pattern;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Arceon-style colour/type patterns and masks (#cc and #type). */
public final class ArceonPalette {
    private static final int MAX_ENTRIES = 1024;

    private ArceonPalette() {
    }

    public static boolean isSpecial(String token) {
        final String lower = token == null ? "" : token.toLowerCase(Locale.ROOT);
        return lower.startsWith("#cc[") || lower.startsWith("#color[")
                || lower.startsWith("#type[");
    }

    public static List<BlockPattern.Entry> entries(String token, HolderLookup<Block> blocks,
                                                   double weight) {
        final String value = argument(token);
        final boolean color = token.toLowerCase(Locale.ROOT).startsWith("#cc[")
                || token.toLowerCase(Locale.ROOT).startsWith("#color[");
        final List<BlockPattern.Entry> entries = new ArrayList<>();
        BuiltInRegistries.BLOCK.forEach(block -> {
            if (entries.size() >= MAX_ENTRIES) {
                return;
            }
            final Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            final String path = id.getPath();
            if (color ? path.startsWith(value + "_") : path.contains(value)) {
                entries.add(new BlockPattern.Entry(block.defaultBlockState(), weight));
            }
        });
        return entries;
    }

    public static boolean matches(BlockState state, String token) {
        final String lower = token.toLowerCase(Locale.ROOT);
        final String value = argument(token);
        final String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return lower.startsWith("#type[") ? path.contains(value) : path.startsWith(value + "_");
    }

    private static String argument(String token) {
        final int open = token.indexOf('[');
        final int close = token.lastIndexOf(']');
        if (open < 0 || close <= open) {
            return "";
        }
        return token.substring(open + 1, close).trim().toLowerCase(Locale.ROOT);
    }
}
