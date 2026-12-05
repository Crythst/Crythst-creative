package io.mikaple.crythst.creative.blueprint;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlueprintCodecTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void vanillaPalettedContainerCodecRoundTripsForAxiomWriter() {
        final Strategy<BlockState> strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
        final PalettedContainer<BlockState> container = new PalettedContainer<>(
                Blocks.VOID_AIR.defaultBlockState(), strategy);
        container.set(0, 0, 0, Blocks.STONE.defaultBlockState());
        container.set(1, 2, 3, Blocks.DIRT.defaultBlockState());
        final var codec = PalettedContainer.codecRW(BlockState.CODEC, strategy,
                Blocks.VOID_AIR.defaultBlockState());
        final var encoded = codec.encodeStart(NbtOps.INSTANCE, container).getOrThrow();
        final PalettedContainer<BlockState> decoded = codec.parse(NbtOps.INSTANCE, encoded)
                .getOrThrow();
        assertEquals(Blocks.STONE.defaultBlockState(), decoded.get(0, 0, 0));
        assertEquals(Blocks.DIRT.defaultBlockState(), decoded.get(1, 2, 3));
        assertEquals(Blocks.VOID_AIR.defaultBlockState(), decoded.get(2, 2, 2));
    }
}
