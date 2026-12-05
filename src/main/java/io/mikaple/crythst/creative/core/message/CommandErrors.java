package io.mikaple.crythst.creative.core.message;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.network.chat.Component;

/** Reusable Brigadier errors shared by every command set. */
public final class CommandErrors {
    public static final SimpleCommandExceptionType PLAYER_ONLY =
            new SimpleCommandExceptionType(Component.literal("This command can only be used by a player"));
    public static final SimpleCommandExceptionType NO_SELECTION =
            new SimpleCommandExceptionType(Component.literal("Make a selection first (//wand, //pos1, //pos2)"));
    public static final SimpleCommandExceptionType NO_CLIPBOARD =
            new SimpleCommandExceptionType(Component.literal("The clipboard is empty"));
    public static final SimpleCommandExceptionType NOTHING_TO_UNDO =
            new SimpleCommandExceptionType(Component.literal("Nothing to undo"));
    public static final SimpleCommandExceptionType NOTHING_TO_REDO =
            new SimpleCommandExceptionType(Component.literal("Nothing to redo"));
    public static final SimpleCommandExceptionType NO_PERMISSION =
            new SimpleCommandExceptionType(Component.literal("You do not have permission for that action"));
    public static final SimpleCommandExceptionType BAD_PATTERN =
            new SimpleCommandExceptionType(Component.literal("Invalid block pattern"));
    public static final SimpleCommandExceptionType BAD_MASK =
            new SimpleCommandExceptionType(Component.literal("Invalid block mask"));
    public static final SimpleCommandExceptionType BAD_NUMBER =
            new SimpleCommandExceptionType(Component.literal("Expected a positive number"));
    public static final SimpleCommandExceptionType DIMENSION_DISABLED =
            new SimpleCommandExceptionType(Component.literal(
                    "Creative tools are disabled in this dimension by default"));

    private CommandErrors() {
    }
}
