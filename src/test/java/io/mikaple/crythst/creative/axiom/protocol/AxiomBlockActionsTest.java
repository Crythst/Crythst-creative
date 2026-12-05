package io.mikaple.crythst.creative.axiom.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AxiomBlockActionsTest {
    @Test
    void decodesSectionBitsetInAxiomOrder() {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeVarInt(1);
        buffer.writeLong(BlockPos.asLong(0, 0, 0));
        for (int i = 0; i < 16 * 16; i++) {
            buffer.writeShort(i == 0 ? 0b0000_0000_0000_0101 : 0);
        }

        final List<BlockPos> positions = AxiomBlockActions.readPositionSet(buffer, 1024);

        assertEquals(List.of(new BlockPos(0, 0, 0), new BlockPos(2, 0, 0)), positions);
    }

    @Test
    void honoursSectionAndPositionLimits() {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeVarInt(2);
        for (int section = 0; section < 2; section++) {
            buffer.writeLong(BlockPos.asLong(section, 0, 0));
            for (int i = 0; i < 16 * 16; i++) {
                buffer.writeShort(i == 0 ? 0b1111_1111_1111_1111 : 0);
            }
        }

        final List<BlockPos> positions = AxiomBlockActions.readPositionSet(buffer, 20);

        assertEquals(20, positions.size());
        assertEquals(new BlockPos(0, 0, 0), positions.getFirst());
        assertEquals(new BlockPos(16 + 3, 0, 0), positions.getLast());
    }
}
