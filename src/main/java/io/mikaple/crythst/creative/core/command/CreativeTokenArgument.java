package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import net.minecraft.commands.arguments.ScoreHolderArgument;

/**
 * One whitespace-delimited token that may contain namespaces, block-state
 * brackets, tags and legacy numeric ids ({@code minecraft:stone},
 * {@code oak_stairs[half=top]}, {@code #minecraft:planks}, {@code 1:5}).
 *
 * <p>Commands use the vanilla {@link ScoreHolderArgument} as the argument type.
 * A custom {@code ArgumentType} needs an entry in the command-argument registry,
 * and that entry cannot be deserialized by vanilla clients. The score-holder
 * argument reads one whitespace-delimited token (everything up to the next
 * space) while keeping the command tree fully vanilla.</p>
 *
 * <p>The parsed score-holder value is not used. The raw token is recovered from
 * Brigadier's parse range so brackets, commas and percent signs reach the
 * pattern/mask parser unchanged.</p>
 */
public final class CreativeTokenArgument {
    private CreativeTokenArgument() {
    }

    /** The vanilla argument type used for pattern and mask tokens. */
    public static ArgumentType<ScoreHolderArgument.Result> token() {
        return ScoreHolderArgument.scoreHolder();
    }

    /** Reads the raw, unmodified token from the parse context. */
    public static String getToken(CommandContext<?> context, String name) {
        for (ParsedCommandNode<?> parsed : context.getNodes()) {
            if (parsed.getNode() instanceof ArgumentCommandNode<?, ?> argument
                    && argument.getName().equals(name)) {
                return parsed.getRange().get(context.getInput());
            }
        }
        throw new IllegalStateException("Missing token argument: " + name);
    }

    /** Reads one whitespace-delimited token, for tests and non-command callers. */
    public static String readToken(StringReader reader) throws CommandSyntaxException {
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
}
