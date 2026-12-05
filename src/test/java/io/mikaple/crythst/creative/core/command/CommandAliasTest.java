package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandAliasTest {
    @Test
    void bareRedirectAliasCarriesTheTargetCommand() throws Exception {
        final CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        final var creative = dispatcher.register(LiteralArgumentBuilder.<Object>literal("creative")
                .then(LiteralArgumentBuilder.<Object>literal("undo")
                        .executes(context -> 7)));
        final var target = creative.getChild("undo");
        final var alias = LiteralArgumentBuilder.<Object>literal("/undo").redirect(target);
        if (target.getCommand() != null) {
            alias.executes(target.getCommand());
        }
        dispatcher.register(alias);
        assertEquals(7, dispatcher.execute(dispatcher.parse("/undo", new Object())));
    }

    @Test
    void redirectAliasStillProvidesArgumentSuggestions() throws Exception {
        final CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        final var creative = dispatcher.register(LiteralArgumentBuilder.<Object>literal("creative")
                .then(LiteralArgumentBuilder.<Object>literal("set")
                        .then(RequiredArgumentBuilder.<Object, String>argument("pattern",
                                        StringArgumentType.word())
                                .suggests((context, builder) -> builder.suggest("stone").buildFuture())
                                .executes(context -> 1))));
        final var target = creative.getChild("set");
        final var alias = LiteralArgumentBuilder.<Object>literal("/set").redirect(target);
        if (target.getCommand() != null) {
            alias.executes(target.getCommand());
        }
        dispatcher.register(alias);
        final var suggestions = dispatcher.getCompletionSuggestions(
                dispatcher.parse("/set st", new Object())).join();
        assertEquals("stone", suggestions.getList().getFirst().getText());
    }

    @Test
    void redirectAliasStillParsesArguments() throws Exception {
        final CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        final var creative = dispatcher.register(LiteralArgumentBuilder.<Object>literal("creative")
                .then(LiteralArgumentBuilder.<Object>literal("set")
                        .then(RequiredArgumentBuilder.<Object, String>argument("pattern",
                                        StringArgumentType.word())
                                .executes(context -> StringArgumentType.getString(context,
                                        "pattern").length()))));
        final var target = creative.getChild("set");
        final var alias = LiteralArgumentBuilder.<Object>literal("/set").redirect(target);
        if (target.getCommand() != null) {
            alias.executes(target.getCommand());
        }
        dispatcher.register(alias);
        assertEquals(5, dispatcher.execute(dispatcher.parse("/set stone", new Object())));
    }
}
