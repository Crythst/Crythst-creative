package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandSuggestionsTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void blockIdSuggestionsAreAvailable() {
        final SuggestionsBuilder builder = new SuggestionsBuilder("sto", 0);
        final var suggestions = BlockStateParser.fillSuggestions(
                BuiltInRegistries.BLOCK, builder, false, false).join();
        assertTrue(suggestions.getList().stream()
                .anyMatch(entry -> entry.getText().contains("stone")));
    }

    @Test
    void blockStatePropertySuggestionsAreAvailable() {
        final SuggestionsBuilder builder = new SuggestionsBuilder("oak_stairs[f", 0);
        final var suggestions = BlockStateParser.fillSuggestions(
                BuiltInRegistries.BLOCK, builder, false, false).join();
        assertTrue(suggestions.getList().stream()
                .anyMatch(entry -> entry.getText().contains("facing")));
    }
}
