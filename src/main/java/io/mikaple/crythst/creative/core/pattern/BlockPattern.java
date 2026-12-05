package io.mikaple.crythst.creative.core.pattern;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Weighted block pattern shared by WorldEdit, Axiom, GoBrush and plot tools.
 *
 * <p>Syntax: {@code stone}, {@code minecraft:oak_stairs[facing=north]},
 * {@code 70%stone,30%dirt}. Percent values are relative weights, not required
 * to add up to 100. Commas inside {@code [...]} are preserved.</p>
 */
public final class BlockPattern {
    /** One weighted state. */
    public record Entry(BlockState state, double weight) {
        public Entry {
            Objects.requireNonNull(state, "state");
            if (!(weight > 0.0) || !Double.isFinite(weight)) {
                throw new IllegalArgumentException("weight must be positive and finite");
            }
        }
    }

    private final List<Entry> entries;
    private final double totalWeight;
    private final String source;

    private BlockPattern(List<Entry> entries, String source) {
        this.entries = List.copyOf(entries);
        this.totalWeight = entries.stream().mapToDouble(Entry::weight).sum();
        this.source = source;
    }

    /** Parses a pattern; throws a Brigadier error suitable for command feedback. */
    public static BlockPattern parse(String input, HolderLookup<Block> blocks)
            throws CommandSyntaxException {
        Objects.requireNonNull(blocks, "blocks");
        final String trimmed = input == null ? "" : input.trim();
        if (trimmed.isEmpty()) {
            throw CommandErrors.BAD_PATTERN.create();
        }
        final List<Entry> entries = new ArrayList<>();
        for (String token : splitTopLevel(trimmed)) {
            final String part = token.trim();
            if (part.isEmpty()) {
                continue;
            }
            double weight = 1.0;
            String stateText = part;
            final int percent = topLevelPercent(part);
            if (percent > 0) {
                try {
                    weight = Double.parseDouble(part.substring(0, percent).trim());
                } catch (NumberFormatException error) {
                    throw CommandErrors.BAD_PATTERN.create();
                }
                stateText = part.substring(percent + 1).trim();
                if (!(weight > 0.0)) {
                    throw CommandErrors.BAD_PATTERN.create();
                }
            }
            if (ArceonPalette.isSpecial(stateText)) {
                entries.addAll(ArceonPalette.entries(stateText, blocks, weight));
                continue;
            }
            if (LegacyBlockIds.looksNumeric(stateText)) {
                final BlockState legacy = LegacyBlockIds.parse(stateText, blocks);
                if (legacy == null) {
                    throw CommandErrors.BAD_PATTERN.create();
                }
                entries.add(new Entry(legacy, weight));
                continue;
            }
            try {
                final BlockState state = BlockStateParser
                        .parseForBlock(blocks, stateText, false).blockState();
                entries.add(new Entry(state, weight));
            } catch (CommandSyntaxException error) {
                throw CommandErrors.BAD_PATTERN.create();
            }
        }
        if (entries.isEmpty()) {
            throw CommandErrors.BAD_PATTERN.create();
        }
        return new BlockPattern(entries, trimmed);
    }

    /** Single-state pattern. */
    public static BlockPattern of(BlockState state) {
        return new BlockPattern(List.of(new Entry(state, 1.0)), state.toString());
    }

    /** Picks a state using the pattern's weights. */
    public BlockState next(RandomSource random) {
        if (entries.size() == 1) {
            return entries.getFirst().state();
        }
        double roll = random.nextDouble() * totalWeight;
        for (Entry entry : entries) {
            roll -= entry.weight();
            if (roll <= 0.0) {
                return entry.state();
            }
        }
        return entries.getLast().state();
    }

    public List<Entry> entries() {
        return entries;
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public boolean alwaysAir() {
        return entries.stream().allMatch(entry -> entry.state().isAir());
    }

    public String source() {
        return source;
    }

    /** Human-readable distribution used by {@code //distr}. */
    public String describeDistribution() {
        final StringBuilder builder = new StringBuilder();
        for (Entry entry : entries) {
            if (!builder.isEmpty()) {
                builder.append(", ");
            }
            builder.append(String.format(Locale.ROOT, "%.1f%% ",
                    entry.weight() / totalWeight * 100.0));
            builder.append(BlockStateParser.serialize(entry.state()));
        }
        return builder.toString();
    }

    /** Splits only on commas outside brackets and quotes. */
    static List<String> splitTopLevel(String input) {
        final List<String> result = new ArrayList<>();
        int depth = 0;
        char quote = 0;
        int start = 0;
        for (int i = 0; i < input.length(); i++) {
            final char c = input.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '[' || c == '{' || c == '(') {
                depth++;
            } else if (c == ']' || c == '}' || c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (c == ',' && depth == 0) {
                result.add(input.substring(start, i));
                start = i + 1;
            }
        }
        result.add(input.substring(start));
        return result;
    }

    private static int topLevelPercent(String input) {
        int depth = 0;
        for (int i = 0; i < input.length(); i++) {
            final char c = input.charAt(i);
            if (c == '[' || c == '{' || c == '(') {
                depth++;
            } else if (c == ']' || c == '}' || c == ')') {
                depth = Math.max(0, depth - 1);
            } else if (c == '%' && depth == 0) {
                return i;
            }
        }
        return -1;
    }
}
