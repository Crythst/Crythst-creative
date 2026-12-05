package io.mikaple.crythst.creative.core.shape;

import io.mikaple.crythst.creative.core.selection.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapesTest {
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(
            net.minecraft.core.registries.Registries.DIMENSION,
            Identifier.fromNamespaceAndPath("minecraft", "overworld"));

    @Test
    void hollowCubeContainsOnlyShell() {
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.cuboid(new BlockPos(0, 0, 0), new BlockPos(4, 4, 4), true,
                (x, y, z) -> positions.add(new BlockPos(x, y, z)));
        assertEquals(5 * 5 * 5 - 3 * 3 * 3, positions.size());
        assertTrue(positions.stream().noneMatch(pos ->
                pos.getX() > 0 && pos.getX() < 4
                        && pos.getY() > 0 && pos.getY() < 4
                        && pos.getZ() > 0 && pos.getZ() < 4));
    }

    @Test
    void lineIsContinuousAndInclusive() {
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.line(new BlockPos(0, 0, 0), new BlockPos(5, 0, 0),
                (x, y, z) -> positions.add(new BlockPos(x, y, z)));
        assertEquals(6, positions.size());
        assertEquals(new BlockPos(0, 0, 0), positions.getFirst());
        assertEquals(new BlockPos(5, 0, 0), positions.getLast());
    }

    @Test
    void wallsCoverPerimeterForEveryY() {
        final Selection selection = Selection.of(OVERWORLD,
                new BlockPos(0, 0, 0), new BlockPos(4, 2, 4));
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.walls(selection, (x, y, z) -> positions.add(new BlockPos(x, y, z)));
        assertEquals((5 + 5 + 3 + 3) * 3, positions.size());
    }

    @Test
    void facesCoverSixSides() {
        final Selection selection = Selection.of(OVERWORLD,
                new BlockPos(0, 0, 0), new BlockPos(2, 2, 2));
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.faces(selection, (x, y, z) -> positions.add(new BlockPos(x, y, z)));
        assertEquals(27 - 1, positions.size());
    }

    @Test
    void sinkCanStopGeneration() {
        final List<BlockPos> positions = new ArrayList<>();
        Shapes.cuboid(new BlockPos(0, 0, 0), new BlockPos(10, 10, 10), false,
                (x, y, z) -> {
                    if (positions.size() >= 3) {
                        return false;
                    }
                    positions.add(new BlockPos(x, y, z));
                    return true;
                });
        assertEquals(3, positions.size());
    }
}
