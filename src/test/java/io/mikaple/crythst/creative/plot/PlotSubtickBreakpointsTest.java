package io.mikaple.crythst.creative.plot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlotSubtickBreakpointsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void cleanup() {
        PlotSubtickBreakpoints.reset();
    }

    @Test
    void exactBlockStateComparisonDetectsPropertyChanges() {
        final BlockState north = Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.NORTH);
        final BlockState east = north.setValue(StairBlock.FACING, Direction.EAST);
        assertTrue(PlotSubtickBreakpoints.sameState(north, north));
        assertFalse(PlotSubtickBreakpoints.sameState(north, east));
        assertFalse(PlotSubtickBreakpoints.sameState(
                Blocks.STONE.defaultBlockState(), Blocks.DIRT.defaultBlockState()));
    }

    @Test
    void armingIsPerPlayerAndResetClearsIt() {
        final UUID first = UUID.randomUUID();
        final UUID second = UUID.randomUUID();
        PlotSubtickBreakpoints.setArmed(first, true);
        assertTrue(PlotSubtickBreakpoints.isArmed(first));
        assertFalse(PlotSubtickBreakpoints.isArmed(second));
        PlotSubtickBreakpoints.reset();
        assertFalse(PlotSubtickBreakpoints.isArmed(first));
    }

    @Test
    void breakpointSubcommandIsRegistered() {
        final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        PlotSubtickCommands.register(dispatcher);
        final CommandNode<CommandSourceStack> subtick = dispatcher.getRoot().getChild("subtick");
        assertNotNull(subtick);
        final CommandNode<CommandSourceStack> breakpoint = subtick.getChild("breakpoint");
        assertNotNull(breakpoint, "/subtick breakpoint is missing");
        assertNotNull(breakpoint.getCommand(), "/subtick breakpoint toggle is missing");
        assertNotNull(breakpoint.getChild("on"));
        assertNotNull(breakpoint.getChild("off"));
        assertNotNull(breakpoint.getChild("clear"));
        assertNotNull(breakpoint.getChild("status"));
    }
}
