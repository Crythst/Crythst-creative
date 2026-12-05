package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import java.util.Collection;
import java.util.List;

/**
 * One whitespace-delimited token that may contain namespaces, block-state
 * brackets, tags and legacy numeric ids ({@code minecraft:stone},
 * {@code oak_stairs[half=top]}, {@code #minecraft:planks}, {@code 1:5}).
 *
 * <p>Brigadier's {@code word()} rejects ':' and '[]', and
 * {@code greedyString()} consumes following numeric arguments, so patterns and
 * masks need their own token reader.</p>
 */
public final class CreativeTokenArgument implements ArgumentType<String> {
    private static final CreativeTokenArgument INSTANCE = new CreativeTokenArgument();

    private CreativeTokenArgument() {
    }

    public static CreativeTokenArgument token() {
        return INSTANCE;
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        final int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }
        if (reader.getCursor() == start) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS
                    .readerExpectedStartOfQuote().createWithContext(reader);
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("stone", "minecraft:oak_stairs[half=top]", "1:5", "#minecraft:planks");
    }
}
