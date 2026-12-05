package io.mikaple.crythst.creative.core.mask;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.mikaple.crythst.creative.core.message.CommandErrors;
import io.mikaple.crythst.creative.core.pattern.ArceonPalette;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.pattern.LegacyBlockIds;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.Objects;

/**
 * Predicate over the live block at a position.
 *
 * <p>Masks deliberately receive the level and position so future ports can
 * add region/biome/height tests without changing every call site.</p>
 */
@FunctionalInterface
public interface BlockMask {
    boolean test(BlockLookup level, int x, int y, int z, BlockState state);

    /** Offset-based application helper. */
    default boolean test(BlockLookup level, net.minecraft.core.BlockPos pos, BlockState state) {
        return test(level, pos.getX(), pos.getY(), pos.getZ(), state);
    }

    /** Minimal read-only view so masks stay unit-testable. */
    interface BlockLookup {
        BlockState state(int x, int y, int z);
    }

    static BlockLookup lookup(net.minecraft.world.level.BlockGetter level) {
        return (x, y, z) -> level.getBlockState(new net.minecraft.core.BlockPos(x, y, z));
    }

    static BlockMask always() {
        return (level, x, y, z, state) -> true;
    }

    static BlockMask never() {
        return (level, x, y, z, state) -> false;
    }

    static BlockMask air() {
        return (level, x, y, z, state) -> state.isAir();
    }

    static BlockMask solid() {
        return (level, x, y, z, state) -> !state.isAir()
                && state.getFluidState().isEmpty()
                && !state.canBeReplaced();
    }

    static BlockMask liquid() {
        return (level, x, y, z, state) -> !state.getFluidState().isEmpty();
    }

    default BlockMask negate() {
        return (level, x, y, z, state) -> !test(level, x, y, z, state);
    }

    default BlockMask and(BlockMask other) {
        Objects.requireNonNull(other, "other");
        return (level, x, y, z, state) -> test(level, x, y, z, state)
                && other.test(level, x, y, z, state);
    }

    default BlockMask or(BlockMask other) {
        Objects.requireNonNull(other, "other");
        return (level, x, y, z, state) -> test(level, x, y, z, state)
                || other.test(level, x, y, z, state);
    }

    /**
     * Parses the shared mask syntax:
     * {@code air}, {@code solid}, {@code liquid}, block ids/states,
     * {@code #tag}, {@code !mask}, {@code a&b}, {@code a|b}, parentheses.
     */
    static BlockMask parse(String input, HolderLookup<Block> blocks)
            throws CommandSyntaxException {
        Objects.requireNonNull(blocks, "blocks");
        final String text = input == null ? "" : input.trim();
        if (text.isEmpty()) {
            throw CommandErrors.BAD_MASK.create();
        }
        final Parser parser = new Parser(text, blocks);
        final BlockMask mask = parser.parseExpression();
        parser.skipWhitespace();
        if (parser.index != text.length()) {
            throw CommandErrors.BAD_MASK.create();
        }
        return mask;
    }

    /** Single block-state mask; accepts a weighted pattern by matching any entry. */
    static BlockMask ofPattern(BlockPattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        return (level, x, y, z, state) -> pattern.entries().stream()
                .anyMatch(entry -> entry.state().equals(state));
    }

    static BlockMask ofState(BlockState state) {
        Objects.requireNonNull(state, "state");
        return (level, x, y, z, current) -> current.equals(state);
    }

    static BlockMask tag(TagKey<Block> tag) {
        Objects.requireNonNull(tag, "tag");
        return (level, x, y, z, state) -> state.typeHolder().is(tag);
    }

    /** Recursive-descent parser for the mask expression grammar. */
    final class Parser {
        private final String text;
        private final HolderLookup<Block> blocks;
        private int index;

        private Parser(String text, HolderLookup<Block> blocks) {
            this.text = text;
            this.blocks = blocks;
        }

        private BlockMask parseExpression() throws CommandSyntaxException {
            BlockMask left = parseTerm();
            while (true) {
                skipWhitespace();
                if (peek('|') || peek(',')) {
                    index++;
                    left = left.or(parseTerm());
                } else {
                    return left;
                }
            }
        }

        private BlockMask parseTerm() throws CommandSyntaxException {
            BlockMask left = parseUnary();
            while (true) {
                skipWhitespace();
                if (peek('&')) {
                    index++;
                    left = left.and(parseUnary());
                } else {
                    return left;
                }
            }
        }

        private BlockMask parseUnary() throws CommandSyntaxException {
            skipWhitespace();
            if (peek('!')) {
                index++;
                return parseUnary().negate();
            }
            if (peek('(')) {
                index++;
                final BlockMask nested = parseExpression();
                skipWhitespace();
                if (!peek(')')) {
                    throw CommandErrors.BAD_MASK.create();
                }
                index++;
                return nested;
            }
            return parseAtom();
        }

        private BlockMask parseAtom() throws CommandSyntaxException {
            skipWhitespace();
            final int start = index;
            while (index < text.length()) {
                final char c = text.charAt(index);
                if (c == '&' || c == '|' || c == '!' || c == '(' || c == ')' || c == ',') {
                    break;
                }
                if (Character.isWhitespace(c)) {
                    break;
                }
                index++;
            }
            final String token = text.substring(start, index).trim();
            if (token.isEmpty()) {
                throw CommandErrors.BAD_MASK.create();
            }
            final String lower = token.toLowerCase(Locale.ROOT);
            return switch (lower) {
                case "air" -> air();
                case "solid" -> solid();
                case "liquid", "fluid" -> liquid();
                case "#solid" -> solid();
                case "#existing" -> (level, x, y, z, state) -> !state.isAir();
                case "#surface" -> (level, x, y, z, state) -> !state.isAir()
                        && level.state(x, y + 1, z).isAir();
                default -> parseToken(token, lower);
            };
        }

        private BlockMask parseToken(String token, String lower) throws CommandSyntaxException {
            if (ArceonPalette.isSpecial(token)) {
                return (level, x, y, z, state) -> ArceonPalette.matches(state, token);
            }
            if (LegacyBlockIds.looksNumeric(token)) {
                final BlockState legacy = LegacyBlockIds.parse(token, blocks);
                if (legacy == null) {
                    throw CommandErrors.BAD_MASK.create();
                }
                return ofState(legacy);
            }
            if (lower.startsWith("%")) {
                try {
                    final double chance = Double.parseDouble(token.substring(1)) / 100.0;
                    return (level, x, y, z, state) -> Math.random() < chance;
                } catch (NumberFormatException error) {
                    throw CommandErrors.BAD_MASK.create();
                }
            }
            if (lower.startsWith("#")) {
                final Identifier id = Identifier.tryParse(token.substring(1));
                if (id == null) {
                    throw CommandErrors.BAD_MASK.create();
                }
                return tag(TagKey.create(Registries.BLOCK, id));
            }
            try {
                return ofState(BlockStateParser.parseForBlock(blocks, token, false).blockState());
            } catch (CommandSyntaxException error) {
                throw CommandErrors.BAD_MASK.create();
            }
        }

        private boolean peek(char c) {
            return index < text.length() && text.charAt(index) == c;
        }

        private void skipWhitespace() {
            while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
        }
    }
}
