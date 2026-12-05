package io.mikaple.crythst.creative.core.mask;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArceonMaskTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void parsesYRangeMask() throws Exception {
        final BlockMask mask = BlockMask.parse("#y[10][20]", BuiltInRegistries.BLOCK);
        final BlockState air = Blocks.AIR.defaultBlockState();
        assertTrue(mask.test((x, y, z) -> air, 0, 15, 0, air));
        assertFalse(mask.test((x, y, z) -> air, 0, 21, 0, air));
        assertFalse(mask.test((x, y, z) -> air, 0, 9, 0, air));
    }

    @Test
    void aboveAndBelowUseExposure() throws Exception {
        final BlockState stone = Blocks.STONE.defaultBlockState();
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockMask.BlockLookup lookup = (x, y, z) -> y <= 0 ? stone : air;
        final BlockMask above = BlockMask.parse("#above", BuiltInRegistries.BLOCK);
        final BlockMask below = BlockMask.parse("#below", BuiltInRegistries.BLOCK);
        assertTrue(above.test(lookup, 0, 0, 0, stone));
        assertFalse(below.test(lookup, 0, 0, 0, stone));
    }

    @Test
    void proximityMasksRespectHorizontalAndThreeDimensionalDistance() throws Exception {
        final BlockState stone = Blocks.STONE.defaultBlockState();
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockMask.BlockLookup flat = (x, y, z) ->
                y == 0 && x == 1 && z == 0 ? stone : air;
        final BlockMask.BlockLookup elevated = (x, y, z) ->
                y == 5 && x == 0 && z == 0 ? stone : air;
        final BlockMask prox = BlockMask.parse("#prox[stone][2]", BuiltInRegistries.BLOCK);
        final BlockMask prox3d = BlockMask.parse("#prox3D[stone][2]", BuiltInRegistries.BLOCK);
        assertTrue(prox.test(flat, 0, 0, 0, air));
        assertFalse(prox3d.test(elevated, 0, 0, 0, air));
        assertTrue(prox3d.test(elevated, 0, 4, 0, air));
    }

    @Test
    void arcAngleUsesSurfaceNormal() throws Exception {
        final BlockState stone = Blocks.STONE.defaultBlockState();
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockMask.BlockLookup lookup = (x, y, z) -> y <= 0 ? stone : air;
        final BlockMask flat = BlockMask.parse("#arcangle[0][30][2]",
                BuiltInRegistries.BLOCK);
        final BlockMask wall = BlockMask.parse("#arcangle[60][90][2]",
                BuiltInRegistries.BLOCK);
        assertTrue(flat.test(lookup, 0, 0, 0, stone));
        assertFalse(wall.test(lookup, 0, 0, 0, stone));
    }

    @Test
    void nestedProximityMaskParses() throws Exception {
        final BlockMask mask = BlockMask.parse("#prox[#cc[red]][3]", BuiltInRegistries.BLOCK);
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockState red = Blocks.WOOL.red().defaultBlockState();
        final BlockMask.BlockLookup lookup = (x, y, z) ->
                x == 1 && y == 0 && z == 0 ? red : air;
        assertTrue(mask.test(lookup, new BlockPos(0, 0, 0), air));
    }
}
