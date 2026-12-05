package io.mikaple.crythst.creative.core.pattern;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Arceon-style colour/type/blend patterns and masks (#cc, #color, #type,
 * #blend).
 *
 * <p>Colour patterns match every block whose registry path starts with the
 * colour name ({@code red_concrete}, {@code red_wool}, ...). Type patterns
 * match whole registry-path segments, so {@code #type[stone]} matches
 * {@code stone}, {@code stone_bricks} and {@code deepslate_stone} but not
 * {@code redstone_lamp}. Multiple values may be separated with commas, for
 * example {@code #cc[red,blue]}.</p>
 */
public final class ArceonPalette {
    private static final int MAX_ENTRIES = 1024;

    private ArceonPalette() {
    }

    public static boolean isSpecial(String token) {
        final String lower = token == null ? "" : token.toLowerCase(Locale.ROOT);
        return lower.startsWith("#cc[") || lower.startsWith("#color[")
                || lower.startsWith("#type[") || lower.startsWith("#blend[");
    }

    public static List<BlockPattern.Entry> entries(String token, HolderLookup<Block> blocks,
                                                   double weight) throws CommandSyntaxException {
        final String lower = token.toLowerCase(Locale.ROOT);
        if (lower.startsWith("#blend[")) {
            return blend(token, blocks, weight);
        }
        final boolean color = lower.startsWith("#cc[") || lower.startsWith("#color[");
        final List<String> values = values(argument(token));
        if (values.isEmpty()) {
            return List.of();
        }
        final List<BlockPattern.Entry> entries = new ArrayList<>();
        final Set<BlockState> seen = new LinkedHashSet<>();
        BuiltInRegistries.BLOCK.forEach(block -> {
            if (entries.size() >= MAX_ENTRIES) {
                return;
            }
            final BlockState state = block.defaultBlockState();
            if (state.isAir()) {
                return;
            }
            final Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            final String path = id.getPath();
            final boolean matches = values.stream().anyMatch(value -> color
                    ? path.startsWith(value + "_")
                    : typeMatches(path, value));
            if (matches && seen.add(state)) {
                entries.add(new BlockPattern.Entry(state, weight));
            }
        });
        return entries;
    }

    public static boolean matches(BlockState state, String token) {
        if (state.isAir()) {
            return false;
        }
        final String lower = token.toLowerCase(Locale.ROOT);
        final String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        final boolean color = !lower.startsWith("#type[");
        final List<String> values = values(argument(token));
        return values.stream().anyMatch(value -> color
                ? path.startsWith(value + "_")
                : typeMatches(path, value));
    }

    private static List<BlockPattern.Entry> blend(String token, HolderLookup<Block> blocks,
                                                  double weight) throws CommandSyntaxException {
        final String inner = argument(token).trim();
        if (inner.isEmpty()) {
            return List.of();
        }
        final BlockPattern pattern = BlockPattern.parse(inner, blocks);
        final List<BlockPattern.Entry> entries = new ArrayList<>(pattern.entries().size());
        for (BlockPattern.Entry entry : pattern.entries()) {
            entries.add(new BlockPattern.Entry(entry.state(), entry.weight() * weight));
        }
        return entries;
    }

    private static boolean typeMatches(String path, String value) {
        if (value.isEmpty()) {
            return false;
        }
        if (path.equals(value)) {
            return true;
        }
        int index = path.indexOf(value);
        while (index >= 0) {
            final int end = index + value.length();
            final boolean left = index == 0 || path.charAt(index - 1) == '_';
            final boolean right = end == path.length() || path.charAt(end) == '_';
            if (left && right) {
                return true;
            }
            index = path.indexOf(value, index + 1);
        }
        return false;
    }

    private static List<String> values(String argument) {
        final List<String> values = new ArrayList<>();
        for (String part : BlockPattern.splitTopLevel(argument)) {
            final String value = part.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return values;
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
