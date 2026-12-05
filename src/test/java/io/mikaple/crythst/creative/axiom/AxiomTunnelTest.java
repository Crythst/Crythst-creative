package io.mikaple.crythst.creative.axiom;

import com.github.luben.zstd.Zstd;
import io.mikaple.crythst.creative.axiom.protocol.AxiomPayloads;
import io.mikaple.crythst.creative.axiom.protocol.AxiomTunnel;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AxiomTunnelTest {
    @Test
    void parsesUncompressedInnerPacket() throws Exception {
        final byte[] payload = "dimension-and-uuid-payload".getBytes();
        final byte[] packet = inner(payload, false);
        final var decoded = AxiomTunnel.decodeInner(packet, 2_097_152);
        assertEquals(AxiomPayloads.RawC2S.SET_BUFFER.id(), decoded.id());
        assertArrayEquals(payload, decoded.payload());
    }

    @Test
    void parsesCompressedInnerPacket() throws Exception {
        final byte[] payload = "a much larger set_buffer payload ".repeat(100).getBytes();
        final byte[] packet = inner(payload, true);
        final var decoded = AxiomTunnel.decodeInner(packet, 2_097_152);
        assertEquals(AxiomPayloads.RawC2S.SET_BUFFER.id(), decoded.id());
        assertArrayEquals(payload, decoded.payload());
    }

    private static byte[] inner(byte[] payload, boolean compressed) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeIdentifier(AxiomPayloads.RawC2S.SET_BUFFER.id());
        buffer.writeInt(payload.length);
        buffer.writeByte(compressed ? 1 : 0);
        if (compressed) {
            buffer.writeBytes(Zstd.compress(payload));
        } else {
            buffer.writeBytes(payload);
        }
        final byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        return bytes;
    }
}
