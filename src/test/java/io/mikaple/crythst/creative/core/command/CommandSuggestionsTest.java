package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.Validatable;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandSuggestionsTest {
    private static SuggestionContext source;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        source = new TestSuggestionContext(
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    @Test
    void blockIdSuggestionsAreAvailable() throws Exception {
        final SuggestionsBuilder builder = new SuggestionsBuilder("sto", 0);
        final var suggestions = BlockStateParser.fillSuggestions(
                context(), builder, false, false).join();
        assertTrue(suggestions.getList().stream()
                .anyMatch(entry -> entry.getText().contains("stone")));
    }

    @Test
    void blockStatePropertySuggestionsAreAvailable() throws Exception {
        final SuggestionsBuilder builder = new SuggestionsBuilder("oak_stairs[f", 0);
        final var suggestions = BlockStateParser.fillSuggestions(
                context(), builder, false, false).join();
        assertTrue(suggestions.getList().stream()
                .anyMatch(entry -> entry.getText().contains("facing")));
    }

    private static CommandContext<SuggestionContext> context() {
        final CommandDispatcher<SuggestionContext> dispatcher = new CommandDispatcher<>();
        dispatcher.register(LiteralArgumentBuilder.<SuggestionContext>literal("x"));
        return dispatcher.parse("x", source).getContext().build("x");
    }

    private static final class TestSuggestionContext implements SuggestionContext {
        private final RegistryAccess registries;

        private TestSuggestionContext(RegistryAccess registries) {
            this.registries = registries;
        }

        @Override
        public Collection<String> onlinePlayerNames() {
            return List.of();
        }

        @Override
        public Collection<String> allTeams() {
            return List.of();
        }

        @Override
        public Stream<Identifier> availableSounds() {
            return Stream.empty();
        }

        @Override
        public Stream<Identifier> availablePostEffects() {
            return Stream.empty();
        }

        @Override
        public MinecraftServer server() {
            return null;
        }

        @Override
        public Level level() {
            return null;
        }

        @Override
        public Set<ResourceKey<Level>> levels() {
            return Set.of();
        }

        @Override
        public Entity entity() {
            return null;
        }

        @Override
        public Vec3 position() {
            return Vec3.ZERO;
        }

        @Override
        public HolderLookup.Provider holderLookups() {
            return registries;
        }

        @Override
        public PermissionSet permissions() {
            return PermissionSet.ALL_PERMISSIONS;
        }

        @Override
        public FeatureFlagSet enabledFeatures() {
            return FeatureFlagSet.of();
        }

        @Override
        public <T extends Validatable> ValidationWrapper<T> getOrCreateValidationWrapper(
                Holder<T> holder, ContextKeySet contextKeySet) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<Suggestions> suggestObjectiveNames(
                CommandContext<?> context, SuggestionsBuilder builder) {
            return Suggestions.empty();
        }

        @Override
        public CompletableFuture<Suggestions> customSuggestion(CommandContext<?> context) {
            return Suggestions.empty();
        }

        @Override
        public <E> CompletableFuture<Suggestions> suggestRegistryElements(
                CommandContext<?> context,
                ResourceKey<? extends net.minecraft.core.Registry<? extends E>> key,
                ElementSuggestionType type, SuggestionsBuilder builder,
                java.util.function.Predicate<E> predicate) {
            final var lookup = holderLookups().lookupOrThrow(key);
            SuggestionContext.super.suggestRegistryElements(lookup, type, builder, predicate);
            return builder.buildFuture();
        }
    }
}
