package io.mikaple.crythst.creative.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import io.mikaple.crythst.creative.arceon.ArceonCommands;
import io.mikaple.crythst.creative.ast.AstCommands;
import io.mikaple.crythst.creative.axiom.AxiomCommands;
import io.mikaple.crythst.creative.blueprint.BlueprintCommands;
import io.mikaple.crythst.creative.brush.BrushCommands;
import io.mikaple.crythst.creative.essential.EssentialCommands;
import io.mikaple.crythst.creative.ezedits.EzEditsCommands;
import io.mikaple.crythst.creative.favs.FavsCommands;
import io.mikaple.crythst.creative.gobrush.GoBrushCommands;
import io.mikaple.crythst.creative.gopaint.GoPaintCommands;
import io.mikaple.crythst.creative.gsit.GSitCommands;
import io.mikaple.crythst.creative.plot.FlyCommand;
import io.mikaple.crythst.creative.plot.PlotCommands;
import io.mikaple.crythst.creative.worldedit.WorldEditCommands;
import io.mikaple.crythst.integration.minecraft.blueprint.BlueprintCommand;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 26.4.1 builds suggestion trees from the command graph and rejects redirects
 * to unattached nodes. Ensure every alias still targets a reachable node after
 * merging with Crythst's library commands.
 */
class CommandTreeValidationTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void allCreativeRedirectsTargetAttachedNodes() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        BlueprintCommand.register(dispatcher, null, null);
        WorldEditCommands.register(dispatcher);
        BrushCommands.register(dispatcher);
        FavsCommands.register(dispatcher);
        GoBrushCommands.register(dispatcher);
        BlueprintCommands.register(dispatcher);
        io.mikaple.crythst.creative.auth.AuthCommands.register(dispatcher);
        AxiomCommands.register(dispatcher);
        AstCommands.register(dispatcher, null);
        ArceonCommands.register(dispatcher);
        EzEditsCommands.register(dispatcher);
        GoPaintCommands.register(dispatcher);
        PlotCommands.register(dispatcher);
        FlyCommand.register(dispatcher);
        EssentialCommands.register(dispatcher);
        GSitCommands.register(dispatcher);

        final Set<CommandNode<CommandSourceStack>> reachable =
                Collections.newSetFromMap(new IdentityHashMap<>());
        final List<CommandNode<CommandSourceStack>> nodes = new ArrayList<>();
        collect(dispatcher.getRoot(), reachable, nodes);
        for (CommandNode<CommandSourceStack> node : nodes) {
            final CommandNode<CommandSourceStack> redirect = node.getRedirect();
            if (redirect != null) {
                assertTrue(reachable.contains(redirect),
                        "redirect from " + node.getName() + " targets an unattached node");
                assertNull(redirect.getRedirect(),
                        "redirect chain from " + node.getName() + " is not supported by the suggestion tree");
            }
        }
    }

    private static void collect(CommandNode<CommandSourceStack> node,
                                Set<CommandNode<CommandSourceStack>> reachable,
                                List<CommandNode<CommandSourceStack>> nodes) {
        if (!nodes.add(node)) {
            return;
        }
        reachable.add(node);
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            collect(child, reachable, nodes);
        }
        final CommandNode<CommandSourceStack> redirect = node.getRedirect();
        if (redirect != null && nodes.add(redirect)) {
            collect(redirect, reachable, nodes);
        }
    }
}
