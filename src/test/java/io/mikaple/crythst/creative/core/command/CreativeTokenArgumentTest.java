package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.mikaple.crythst.creative.arceon.ArceonCommands;
import io.mikaple.crythst.creative.ast.AstCommands;
import io.mikaple.crythst.creative.axiom.AxiomCommands;
import io.mikaple.crythst.creative.brush.BrushCommands;
import io.mikaple.crythst.creative.ezedits.EzEditsCommands;
import io.mikaple.crythst.creative.gopaint.GoPaintCommands;
import io.mikaple.crythst.creative.plot.PlotCommands;
import io.mikaple.crythst.creative.plot.PlotSubtickCommands;
import io.mikaple.crythst.creative.worldedit.WorldEditCommands;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.ScoreHolderArgument;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.commands.suggestions.CustomSuggestion;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.storage.loot.Validatable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeTokenArgumentTest {
    private static final ParseContext SOURCE = new ParseContext() {
        @Override
        public boolean allowsSelectors() {
            return true;
        }

        @Override
        public PermissionSet permissions() {
            return PermissionSet.ALL_PERMISSIONS;
        }

        @Override
        public HolderGetter.Provider holderGetters() {
            return null;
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
    };

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void acceptsNamespacesStatesAndLegacyIds() throws Exception {
        assertEquals("minecraft:oak_stairs[half=top]",
                CreativeTokenArgument.readToken(new StringReader(
                        "minecraft:oak_stairs[half=top] radius")));
        assertEquals("1:5", CreativeTokenArgument.readToken(new StringReader("1:5 3")));
        assertEquals("#minecraft:planks", CreativeTokenArgument.readToken(
                new StringReader("#minecraft:planks")));
        assertEquals("50%stone,50%dirt", CreativeTokenArgument.readToken(
                new StringReader("50%stone,50%dirt")));
        assertEquals("!air&!water", CreativeTokenArgument.readToken(
                new StringReader("!air&!water")));
    }

    @Test
    void usesVanillaScoreHolderArgument() {
        final ArgumentType<?> type = CreativeTokenArgument.token();
        assertTrue(isVanilla(type.getClass()));
        final SerializableArgument<?> argument = assertDoesNotThrow(
                () -> SerializableArgument.unwrapOrThrow(type),
                "the token argument must have vanilla serializer metadata");
        assertTrue(argument instanceof ScoreHolderArgument,
                "the token argument should unwrap to the vanilla score-holder argument");
    }

    @Test
    void recoversRawTokenFromParseRange() throws Exception {
        final CommandDispatcher<ParseContext> dispatcher = new CommandDispatcher<>();
        dispatcher.register(com.mojang.brigadier.builder.LiteralArgumentBuilder
                .<ParseContext>literal("token")
                .then(com.mojang.brigadier.builder.RequiredArgumentBuilder
                        .<ParseContext, ScoreHolderArgument.Result>argument(
                                "value", CreativeTokenArgument.token())
                        .executes(context -> CreativeTokenArgument
                                .getToken(context, "value")
                                .equals("minecraft:oak_stairs[half=top]") ? 1 : 0)));
        assertEquals(1, dispatcher.execute(dispatcher.parse(
                "token minecraft:oak_stairs[half=top]", SOURCE)));
    }

    @Test
    void creativeCommandTreesOnlyUseVanillaArguments() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        WorldEditCommands.register(dispatcher);
        BrushCommands.register(dispatcher);
        PlotCommands.register(dispatcher);
        PlotSubtickCommands.register(dispatcher);
        AxiomCommands.register(dispatcher);
        AstCommands.register(dispatcher);
        ArceonCommands.register(dispatcher);
        EzEditsCommands.register(dispatcher);
        GoPaintCommands.register(dispatcher);

        final Set<ArgumentType<?>> types = new LinkedHashSet<>();
        final Deque<CommandNode<CommandSourceStack>> pending = new ArrayDeque<>();
        pending.add(dispatcher.getRoot());
        while (!pending.isEmpty()) {
            final CommandNode<CommandSourceStack> node = pending.removeFirst();
            if (node instanceof ArgumentCommandNode<?, ?> argument) {
                types.add(argument.getType());
            }
            pending.addAll(node.getChildren());
        }

        boolean sawScoreHolder = false;
        for (ArgumentType<?> type : types) {
            assertTrue(isVanilla(type.getClass()),
                    () -> "custom command argument type would break vanilla clients: "
                            + type.getClass().getName());
            final SerializableArgument<?> argument = assertDoesNotThrow(
                    () -> SerializableArgument.unwrapOrThrow(type),
                    () -> "unserializable command argument type: " + type.getClass().getName());
            if (argument instanceof ScoreHolderArgument) {
                sawScoreHolder = true;
            }
        }
        assertTrue(sawScoreHolder,
                "patterns and masks should use the vanilla score-holder token argument");
        assertTrue(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.keySet().stream()
                        .noneMatch(id -> id.getNamespace().equals("crythst")),
                "vanilla clients cannot deserialize custom command argument types");
        assertTrue(BuiltInRegistries.COMMAND_SUGGESTION_TYPE.keySet().stream()
                        .noneMatch(id -> id.getNamespace().equals("crythst")),
                "vanilla clients cannot deserialize custom suggestion types");
    }

    @Test
    void creativeTreeSurvivesTheVanillaCommandPacketCodec() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        WorldEditCommands.register(dispatcher);
        BrushCommands.register(dispatcher);
        PlotCommands.register(dispatcher);
        PlotSubtickCommands.register(dispatcher);
        AxiomCommands.register(dispatcher);
        AstCommands.register(dispatcher);
        ArceonCommands.register(dispatcher);
        EzEditsCommands.register(dispatcher);
        GoPaintCommands.register(dispatcher);

        final ClientboundCommandsPacket packet = new ClientboundCommandsPacket(
                dispatcher.getRoot(), new TestNodeInspector());
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        ClientboundCommandsPacket.STREAM_CODEC.encode(buffer, packet);
        final ClientboundCommandsPacket decoded =
                ClientboundCommandsPacket.STREAM_CODEC.decode(buffer);

        final RootCommandNode<CommandSourceStack> root =
                decoded.getRoot(new TestNodeBuilder());

        final CommandNode<CommandSourceStack> creative = root.getChild("creative");
        assertNotNull(creative, "/creative is missing from the decoded tree");
        assertNotNull(creative.getChild("set"), "//set is missing from the decoded tree");
        assertNotNull(creative.getChild("replace"), "//replace is missing from the decoded tree");
        assertNotNull(root.getChild("brush"), "/brush is missing from the decoded tree");
        assertNotNull(root.getChild("axiomhandshake"),
                "/axiomhandshake is missing from the decoded tree");
        assertNotNull(root.getChild("ast"), "/ast is missing from the decoded tree");
        assertNotNull(root.getChild("//colorreplace"),
                "//colorreplace is missing from the decoded tree");
        assertNotNull(root.getChild("//ez"), "//ez is missing from the decoded tree");
        assertNotNull(root.getChild("gopaint"),
                "/gopaint is missing from the decoded tree");
        final var pNode = root.getChild("p");
        assertNotNull(pNode, "/p is missing");
        assertNotNull(pNode.getRedirect(), "/p is not a redirect");
        assertNotNull(pNode.getRedirect().getChild("h"), "/p h alias is missing");
        assertNotNull(root.getChild("plot").getChild("h"), "/plot h alias is missing");
        final var subtickNode = root.getChild("subtick");
        assertNotNull(subtickNode, "/subtick is missing");
        assertNotNull(subtickNode.getChild("step"), "/subtick step is missing");
        assertNotNull(subtickNode.getChild("autostep"), "/subtick autostep is missing");
        assertNotNull(subtickNode.getChild("autostop"), "/subtick autostop is missing");
        assertNotNull(subtickNode.getChild("autodelay"), "/subtick autodelay is missing");
    }

    private static boolean isVanilla(Class<?> type) {
        final String name = type.getName();
        return name.startsWith("net.minecraft.") || name.startsWith("com.mojang.");
    }

    private static final class TestNodeInspector
            implements ClientboundCommandsPacket.NodeInspector<CommandSourceStack> {
        @Override
        public boolean isExecutable(CommandNode<? extends CommandSourceStack> node) {
            return node.getCommand() != null;
        }

        @Override
        public boolean isRestricted(CommandNode<? extends CommandSourceStack> node) {
            return false;
        }
    }

    private static final class TestNodeBuilder
            implements ClientboundCommandsPacket.NodeBuilder<CommandSourceStack> {
        @Override
        public ArgumentBuilder<CommandSourceStack, ?> createLiteral(String name) {
            return Commands.literal(name);
        }

        @Override
        public ArgumentBuilder<CommandSourceStack, ?> createArgument(
                String name, ArgumentType<?> type, CustomSuggestion suggestion) {
            final RequiredArgumentBuilder<CommandSourceStack, ?> builder =
                    Commands.argument(name, type);
            if (suggestion != null) {
                builder.suggests(suggestion.toBrigadier());
            }
            return builder;
        }

        @Override
        public ArgumentBuilder<CommandSourceStack, ?> configure(
                ArgumentBuilder<CommandSourceStack, ?> builder,
                boolean executable,
                boolean restricted) {
            if (executable) {
                builder.executes(context -> 0);
            }
            if (restricted) {
                builder.requires(source -> false);
            }
            return builder;
        }
    }
}
