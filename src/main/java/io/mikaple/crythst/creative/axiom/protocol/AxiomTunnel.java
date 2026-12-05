package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.axiom.AxiomConfig;
import io.mikaple.crythst.creative.axiom.AxiomConfigs;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Axiom 6.x {@code axiom:tunnel} envelope:
 * {@code flags byte + chunk}; FIRST=1, LAST=2. The inner payload is
 * {@code Identifier + uncompressedSize + flags + bytes}; flags bit 1 means
 * zstd compression.
 */
public final class AxiomTunnel {
    private static final int FIRST = 1;
    private static final int LAST = 2;
    private static final int COMPRESSED = 1;
    private static final Map<UUID, ByteArrayOutputStream> BUFFERS = new ConcurrentHashMap<>();

    private AxiomTunnel() {
    }

    public static void handle(ServerPlayer player, byte[] data) {
        if (data == null || data.length == 0) {
            return;
        }
        final AxiomConfig config = AxiomConfigs.get();
        final int flags = data[0] & 0xFF;
        if ((flags & FIRST) != 0) {
            BUFFERS.put(player.getUUID(), new ByteArrayOutputStream());
        }
        final ByteArrayOutputStream output = BUFFERS.get(player.getUUID());
        if (output == null) {
            return;
        }
        output.write(data, 1, data.length - 1);
        if (output.size() > config.maximumTunnelPacketSize + 1024) {
            BUFFERS.remove(player.getUUID());
            return;
        }
        if ((flags & LAST) == 0) {
            return;
        }
        BUFFERS.remove(player.getUUID());
        try {
            dispatch(player, output.toByteArray(), config);
        } catch (IOException | RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom tunnel failed for {}", player.getScoreboardName(),
                    error);
        }
    }

    /** Parses the inner tunnel envelope; package-visible for protocol tests. */
    public static Decoded decodeInner(byte[] packet, int maximumSize) throws IOException {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(packet));
        final Identifier packetId = buffer.readIdentifier();
        final int uncompressedSize = buffer.readInt();
        final int flags = buffer.readByte() & 0xFF;
        final byte[] payload = new byte[buffer.readableBytes()];
        buffer.readBytes(payload);
        if (uncompressedSize < 0 || uncompressedSize > maximumSize) {
            throw new IOException("Tunnel payload exceeds " + maximumSize);
        }
        final byte[] decoded = (flags & COMPRESSED) != 0
                ? AxiomZstd.decompress(payload, uncompressedSize) : payload;
        return new Decoded(packetId, decoded);
    }

    public record Decoded(Identifier id, byte[] payload) {
    }

    public static void clear(UUID uuid) {
        BUFFERS.remove(uuid);
    }

    public static void clearAll() {
        BUFFERS.clear();
    }

    private static void dispatch(ServerPlayer player, byte[] packet, AxiomConfig config)
            throws IOException {
        final Decoded decodedPacket = decodeInner(packet, config.maximumTunnelPacketSize);
        final Identifier packetId = decodedPacket.id();
        final byte[] decoded = decodedPacket.payload();
        if (packetId.equals(AxiomPayloads.RawC2S.SET_BUFFER.id())) {
            AxiomBufferHandler.handle(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.SET_BLOCK.id())) {
            AxiomActions.setBlock(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.REQUEST_CHUNK_DATA.id())) {
            AxiomChunkResponse.handle(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.REQUEST_ENTITY_DATA.id())) {
            AxiomEntityActions.requestData(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.SPAWN_ENTITY.id())) {
            AxiomEntityActions.spawn(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.MANIPULATE_ENTITY.id())) {
            AxiomEntityActions.manipulate(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.TICK_BLOCKS.id())) {
            AxiomBlockActions.tickBlocks(player, decoded);
        } else if (packetId.equals(AxiomPayloads.RawC2S.FIX_AREA.id())) {
            AxiomBlockActions.fixArea(player, decoded);
        }
    }
}
