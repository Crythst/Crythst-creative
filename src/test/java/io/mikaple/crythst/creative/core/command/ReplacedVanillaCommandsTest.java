package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.commands.suggestions.CustomSuggestion;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseBox;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.Validatable;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReplacedVanillaCommandsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void registersMinecraftNamespaceAliasesForReplacedVanillaCommands() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        Commands.registerVanillaCommands(dispatcher, Commands.CommandSelection.ALL,
                Commands.createValidationContext());
        ReplacedVanillaCommands.registerAliases(dispatcher);

        final RootCommandNode<CommandSourceStack> root = dispatcher.getRoot();
        for (String name : List.of("gamemode", "weather", "time", "tp", "teleport",
                "msg", "tell", "w")) {
            assertNotNull(root.getChild("minecraft:" + name),
                    "/minecraft:" + name + " alias is missing");
        }
        assertSame(root.getChild("teleport"),
                root.getChild("minecraft:tp").getRedirect(),
                "/minecraft:tp should jump straight to vanilla /teleport");
        assertSame(root.getChild("gamemode"),
                root.getChild("minecraft:gamemode").getRedirect());

        // Both tree converters accept the aliases without double redirects.
        assertNotNull(SuggestionBox.fromFullTree(dispatcher));
        assertNotNull(ParseBox.fromFullTree(dispatcher));

        final CommandSourceStack op = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO,
                Vec2.ZERO, null, PermissionSet.ALL_PERMISSIONS, null, (Entity) null);
        final var parsed = dispatcher.parse("minecraft:weather clear", op);
        assertTrue(parsed.getExceptions().isEmpty());
        assertFalse(parsed.getReader().canRead(),
                "operator should parse /minecraft:weather clear");
        assertTrue(parsed.getContext().getNodes().stream()
                        .anyMatch(node -> node.getNode().getName().equals("minecraft:weather")),
                "the namespaced alias should participate in parsing");

        final CommandSourceStack player = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO,
                Vec2.ZERO, null, LevelBasedPermissionSet.ALL, null, (Entity) null);
        final var denied = dispatcher.parse("minecraft:weather clear", player);
        assertTrue(denied.getReader().canRead(),
                "namespace aliases keep vanilla OP requirements for normal players");
    }

    @Test
    void customTpRootReplacesVanillaRedirectAndKeepsVanillaAlias() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        Commands.registerVanillaCommands(dispatcher, Commands.CommandSelection.ALL,
                Commands.createValidationContext());
        ReplacedVanillaCommands.registerAliases(dispatcher);
        io.mikaple.crythst.creative.essential.TeleportCommands.registerRoot(dispatcher);

        final RootCommandNode<CommandSourceStack> root = dispatcher.getRoot();
        final CommandNode<CommandSourceStack> tp = root.getChild("tp");
        assertNotNull(tp, "/tp root is missing");
        assertNull(tp.getRedirect(), "/tp must not redirect to vanilla /teleport");
        assertNotNull(tp.getChild("x"), "/tp x/player argument is missing");
        assertNotNull(tp.getChild("x").getCommand(), "/tp <player> must be executable");
        final CommandNode<CommandSourceStack> y = tp.getChild("x").getChild("y");
        assertNotNull(y, "/tp x y is missing");
        final CommandNode<CommandSourceStack> z = y.getChild("z");
        assertNotNull(z, "/tp x y z is missing");
        assertNotNull(z.getCommand(), "/tp x y z must be executable");
        assertNotNull(z.getChild("world"), "/tp x y z world is missing");
        assertNotNull(z.getChild("world").getCommand(), "/tp x y z world must be executable");
        assertSame(root.getChild("teleport"),
                root.getChild("minecraft:tp").getRedirect(),
                "/minecraft:tp must still point to vanilla /teleport");
        final SuggestionBox box = SuggestionBox.fromFullTree(dispatcher);
        assertNotNull(box);
        final SuggestionContext player = new TestSuggestionContext(
                LevelBasedPermissionSet.ALL);
        for (String command : List.of("tp Steve", "tp 1 2 3", "tp 1 2 3 plot",
                "tp ~ ~ ~", "tp -10.5 64 20.25",
                "tp 1 2 3 minecraft:overworld",
                "tp 1 2 3 crythst_creative:plot")) {
            final var parsed = box.parse(command, player);
            assertTrue(parsed.parseResults().getExceptions().isEmpty(),
                    command + " should parse in the suggestion tree");
            assertFalse(parsed.parseResults().getReader().canRead(),
                    command + " should consume the whole command in the suggestion tree");
        }
    }

    @Test
    void replacedRootsAreExposedOnlyForTheirIntendedPlayers() {
        assertTrue(ReplacedVanillaCommands.visibleRoot("gamemode", true, true, true));
        assertFalse(ReplacedVanillaCommands.visibleRoot("gamemode", true, false, true));
        assertTrue(ReplacedVanillaCommands.visibleRoot("weather", true, true, true));
        assertTrue(ReplacedVanillaCommands.visibleRoot("time", true, true, true));
        assertFalse(ReplacedVanillaCommands.visibleRoot("time", true, true, false));
        assertFalse(ReplacedVanillaCommands.visibleRoot("tp", true, false, false));
        assertFalse(ReplacedVanillaCommands.visibleRoot("tp", false, true, true));
        assertFalse(ReplacedVanillaCommands.visibleRoot("teleport", true, true, true));
        assertFalse(ReplacedVanillaCommands.visibleRoot("other", true, true, true));
    }

    @Test
    void treeAugmenterAddsReplacedRootsAndHidesRedirectTargetsFromRoot() {
        final PermissionProviderCheck<SuggestionContext> gamemaster =
                new PermissionProviderCheck<>(CommandPermissionLevels.LEVEL_GAMEMASTERS);
        final RootCommandNode<SuggestionContext> root = new RootCommandNode<>();
        final LiteralCommandNode<SuggestionContext> gamemode = LiteralArgumentBuilder
                .<SuggestionContext>literal("gamemode")
                .requires(gamemaster)
                .then(LiteralArgumentBuilder.<SuggestionContext>literal("creative")
                        .executes(context -> 1))
                .build();
        final LiteralCommandNode<SuggestionContext> teleport = LiteralArgumentBuilder
                .<SuggestionContext>literal("teleport")
                .requires(gamemaster)
                .then(LiteralArgumentBuilder.<SuggestionContext>literal("target")
                        .executes(context -> 1))
                .build();
        final LiteralCommandNode<SuggestionContext> tp = LiteralArgumentBuilder
                .<SuggestionContext>literal("tp")
                .requires(gamemaster)
                .redirect(teleport)
                .build();
        root.addChild(gamemode);
        root.addChild(teleport);
        root.addChild(tp);

        final SuggestionContext player = new TestSuggestionContext(
                LevelBasedPermissionSet.ALL);
        final RootCommandNode<SuggestionContext> output = new RootCommandNode<>();
        final Map<CommandNode<SuggestionContext>, CommandNode<SuggestionContext>> map =
                new HashMap<>();
        map.put(root, output);
        CommandTreeAugmenter.fillUsableCommands(root, output, player, map,
                (node, context) -> node.getName().equals("gamemode")
                        || node.getName().equals("tp"));

        assertNotNull(output.getChild("gamemode"),
                "eligible replaced root should be sent");
        assertNotNull(output.getChild("gamemode").getChild("creative"));
        assertNull(output.getChild("teleport"),
                "hidden redirect target must not appear as a root command");
        final CommandNode<SuggestionContext> tpNode = output.getChild("tp");
        assertNotNull(tpNode, "replaced /tp should be sent");
        assertNotNull(tpNode.getRedirect(), "sent /tp should still redirect");
        assertNotNull(tpNode.getRedirect().getChild("target"),
                "hidden redirect target subtree should be included");

        final ClientboundCommandsPacket packet = new ClientboundCommandsPacket(
                output, new TestNodeInspector());
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundCommandsPacket.STREAM_CODEC.encode(buffer, packet);
        final ClientboundCommandsPacket decoded =
                ClientboundCommandsPacket.STREAM_CODEC.decode(buffer);
        final RootCommandNode<SuggestionContext> decodedRoot =
                decoded.getRoot(new TestNodeBuilder());
        assertNotNull(decodedRoot.getChild("gamemode"));
        assertNull(decodedRoot.getChild("teleport"));
        assertNotNull(decodedRoot.getChild("tp"));
        assertNotNull(decodedRoot.getChild("tp").getRedirect());
        assertNotNull(decodedRoot.getChild("tp").getRedirect().getChild("target"));
    }

    @Test
    void treeAugmenterDoesNotDuplicateNormallyVisibleCommands() {
        final PermissionProviderCheck<SuggestionContext> gamemaster =
                new PermissionProviderCheck<>(CommandPermissionLevels.LEVEL_GAMEMASTERS);
        final RootCommandNode<SuggestionContext> root = new RootCommandNode<>();
        final LiteralCommandNode<SuggestionContext> gamemode = LiteralArgumentBuilder
                .<SuggestionContext>literal("gamemode")
                .requires(gamemaster)
                .build();
        root.addChild(gamemode);
        final SuggestionContext op = new TestSuggestionContext(PermissionSet.ALL_PERMISSIONS);
        final RootCommandNode<SuggestionContext> output = new RootCommandNode<>();
        final Map<CommandNode<SuggestionContext>, CommandNode<SuggestionContext>> map =
                new HashMap<>();
        map.put(root, output);
        CommandTreeAugmenter.fillUsableCommands(root, output, op, map,
                (node, context) -> false);
        assertNotNull(output.getChild("gamemode"));
    }

    private static final class TestNodeInspector
            implements ClientboundCommandsPacket.NodeInspector<PermissionSetSupplier> {
        @Override
        public boolean isExecutable(
                CommandNode<? extends PermissionSetSupplier> node) {
            return node.getCommand() != null;
        }

        @Override
        public boolean isRestricted(
                CommandNode<? extends PermissionSetSupplier> node) {
            return false;
        }
    }

    private static final class TestNodeBuilder
            implements ClientboundCommandsPacket.NodeBuilder<SuggestionContext> {
        @Override
        public ArgumentBuilder<SuggestionContext, ?> createLiteral(String name) {
            return LiteralArgumentBuilder.literal(name);
        }

        @Override
        public ArgumentBuilder<SuggestionContext, ?> createArgument(
                String name, ArgumentType<?> type, CustomSuggestion suggestion) {
            final RequiredArgumentBuilder<SuggestionContext, ?> builder =
                    RequiredArgumentBuilder.argument(name, type);
            if (suggestion != null) {
                builder.suggests(suggestion.toBrigadier());
            }
            return builder;
        }

        @Override
        public ArgumentBuilder<SuggestionContext, ?> configure(
                ArgumentBuilder<SuggestionContext, ?> builder,
                boolean executable, boolean restricted) {
            if (executable) {
                builder.executes(context -> 0);
            }
            if (restricted) {
                builder.requires(source -> false);
            }
            return builder;
        }
    }

    private static final class TestSuggestionContext implements SuggestionContext {
        private final PermissionSet permissions;

        private TestSuggestionContext(PermissionSet permissions) {
            this.permissions = permissions;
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
            return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }

        @Override
        public PermissionSet permissions() {
            return permissions;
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
                ResourceKey<? extends Registry<? extends E>> key,
                ElementSuggestionType type, SuggestionsBuilder builder,
                java.util.function.Predicate<E> predicate) {
            final var lookup = holderLookups().lookupOrThrow(key);
            SuggestionContext.super.suggestRegistryElements(lookup, type, builder, predicate);
            return builder.buildFuture();
        }
    }
}
