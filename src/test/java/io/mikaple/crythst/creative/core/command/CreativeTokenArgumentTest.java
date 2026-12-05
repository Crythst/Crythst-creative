package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.mikaple.crythst.creative.arceon.ArceonCommands;
import io.mikaple.crythst.creative.ast.AstCommands;
import io.mikaple.crythst.creative.axiom.AxiomCommands;
import io.mikaple.crythst.creative.ezedits.EzEditsCommands;
import io.mikaple.crythst.creative.gopaint.GoPaintCommands;
import io.mikaple.crythst.creative.brush.BrushCommands;
import io.mikaple.crythst.creative.plot.PlotCommands;
import io.mikaple.crythst.creative.worldedit.WorldEditCommands;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ScoreHolderArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.flag.FeatureFlags;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreativeTokenArgumentTest {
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
        assertEquals(ScoreHolderArgument.class, type.getClass());
        assertDoesNotThrow(() -> ArgumentTypeInfos.byClass(type),
                "the token argument must have vanilla serializer metadata");
    }

    @Test
    void recoversRawTokenFromParseRange() throws Exception {
        final CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        dispatcher.register(com.mojang.brigadier.builder.LiteralArgumentBuilder
                .<Object>literal("token")
                .then(com.mojang.brigadier.builder.RequiredArgumentBuilder
                        .<Object, ScoreHolderArgument.Result>argument(
                                "value", CreativeTokenArgument.token())
                        .executes(context -> CreativeTokenArgument
                                .getToken(context, "value")
                                .equals("minecraft:oak_stairs[half=top]") ? 1 : 0)));
        assertEquals(1, dispatcher.execute(dispatcher.parse(
                "token minecraft:oak_stairs[half=top]", new Object())));
    }

    @Test
    void creativeCommandTreesOnlyUseVanillaArguments() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        WorldEditCommands.register(dispatcher);
        BrushCommands.register(dispatcher);
        PlotCommands.register(dispatcher);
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

        assertTrue(types.stream().anyMatch(type -> type instanceof ScoreHolderArgument),
                "patterns and masks should use the vanilla score-holder token argument");
        for (ArgumentType<?> type : types) {
            assertTrue(isVanilla(type.getClass()),
                    () -> "custom command argument type would break vanilla clients: "
                            + type.getClass().getName());
            assertDoesNotThrow(() -> ArgumentTypeInfos.byClass(type),
                    () -> "unregistered command argument type: " + type.getClass().getName());
        }
    }

    @Test
    void creativeTreeSurvivesTheVanillaCommandPacketCodec() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        WorldEditCommands.register(dispatcher);
        BrushCommands.register(dispatcher);
        PlotCommands.register(dispatcher);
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

        final CommandBuildContext buildContext = CommandBuildContext.simple(
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                FeatureFlags.VANILLA_SET);
        final RootCommandNode<CommandSourceStack> root =
                decoded.getRoot(buildContext, new TestNodeBuilder());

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
    }

    private static boolean isVanilla(Class<?> type) {
        final String name = type.getName();
        return name.startsWith("net.minecraft.") || name.startsWith("com.mojang.");
    }

    private static final class TestNodeInspector
            implements ClientboundCommandsPacket.NodeInspector<CommandSourceStack> {
        @Override
        public Identifier suggestionId(ArgumentCommandNode<CommandSourceStack, ?> node) {
            return null;
        }

        @Override
        public boolean isExecutable(CommandNode<CommandSourceStack> node) {
            return node.getCommand() != null;
        }

        @Override
        public boolean isRestricted(CommandNode<CommandSourceStack> node) {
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
                String name, ArgumentType<?> type, Identifier suggestionId) {
            return Commands.argument(name, type);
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
