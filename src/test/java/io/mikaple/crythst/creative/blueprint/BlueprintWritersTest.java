package io.mikaple.crythst.creative.blueprint;

import io.mikaple.crythst.api.blueprint.Blueprint;
import io.mikaple.crythst.api.blueprint.BlueprintFormat;
import io.mikaple.crythst.api.blueprint.BlueprintReader;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlueprintWritersTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @TempDir
    Path directory;

    @Test
    void spongeWriteReadRoundTrip() throws Exception {
        final RegionSnapshot snapshot = snapshot();
        final Path file = directory.resolve("test.schem");
        BlueprintWriters.writeSponge(snapshot, file, "test", "tester");
        final Blueprint blueprint = BlueprintReader.read(file, BuiltInRegistries.BLOCK);
        assertEquals(BlueprintFormat.SPONGE_V3, blueprint.format());
        assertEquals(4, blueprint.sizeX());
        assertEquals(2, blueprint.sizeY());
        assertEquals(4, blueprint.sizeZ());
        assertEquals(Blocks.STONE.defaultBlockState(), blueprint.stateAt(0, 0, 0));
        assertEquals(Blocks.CHEST.defaultBlockState(), blueprint.stateAt(1, 1, 1));
        assertTrue(blueprint.blockEntityAt(1, 1, 1) != null);
    }

    @Test
    void vanillaWriteReadRoundTrip() throws Exception {
        final RegionSnapshot snapshot = snapshot();
        final Path file = directory.resolve("test.nbt");
        BlueprintWriters.writeVanilla(snapshot, file);
        final Blueprint blueprint = BlueprintReader.read(file, BuiltInRegistries.BLOCK);
        assertEquals(BlueprintFormat.VANILLA_STRUCTURE, blueprint.format());
        assertEquals(4, blueprint.sizeX());
    }

    @Test
    void axiomWriteReadRoundTrip() throws Exception {
        final RegionSnapshot snapshot = snapshot();
        final Path file = directory.resolve("test.bp");
        BlueprintWriters.writeAxiom(snapshot, file, "test", "tester");
        final Blueprint blueprint = BlueprintReader.read(file, BuiltInRegistries.BLOCK);
        assertEquals(BlueprintFormat.AXIOM_BLUEPRINT, blueprint.format());
        assertEquals(4, blueprint.sizeX());
        assertEquals(2, blueprint.sizeY());
        assertEquals(4, blueprint.sizeZ());
        assertEquals(Blocks.STONE.defaultBlockState(), blueprint.stateAt(0, 0, 0));
        assertEquals(Blocks.CHEST.defaultBlockState(), blueprint.stateAt(1, 1, 1));
    }

    private static RegionSnapshot snapshot() throws Exception {
        final RegionBounds bounds = new RegionBounds(0, 0, 3, 3, 0, 2);
        final int sizeX = 4;
        final int sizeY = 3;
        final int sizeZ = 4;
        final BlockState[] states = new BlockState[sizeX * sizeY * sizeZ];
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    states[(y * sizeZ + z) * sizeX + x] = y == 0
                            ? Blocks.STONE.defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                }
            }
        }
        states[(1 * sizeZ + 1) * sizeX + 1] = Blocks.CHEST.defaultBlockState();
        final CompoundTag chest = new CompoundTag();
        chest.putString("id", "minecraft:chest");
        final Constructor<RegionSnapshot> constructor = RegionSnapshot.class.getDeclaredConstructor(
                RegionBounds.class, int.class, int.class, int.class, BlockState[].class, Map.class);
        constructor.setAccessible(true);
        return constructor.newInstance(bounds, sizeX, sizeY, sizeZ, states,
                Map.of(new BlockPos(1, 1, 1), chest));
    }
}
