package io.mikaple.crythst.creative.axiom.protocol;

import net.minecraft.SharedConstants;
import net.minecraft.core.IdMapper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player Axiom protocol state.
 *
 * <p>Normally this is the server protocol and the vanilla block-state registry.
 * When ViaVersion translates a mismatched client, {@link AxiomViaVersion}
 * installs the client's protocol version and a client-id -> server-block-state
 * mapper so Axiom's custom payloads can be decoded and encoded in the client's
 * format.</p>
 */
public final class AxiomClientProtocol {
    public record State(int protocol, IdMapper<BlockState> blockRegistry,
                        int blockRegistrySize) {
    }

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private AxiomClientProtocol() {
    }

    public static void clear(UUID uuid) {
        STATES.remove(uuid);
    }

    public static void clearAll() {
        STATES.clear();
    }

    public static int protocol(ServerPlayer player) {
        final State state = STATES.get(player.getUUID());
        return state == null ? SharedConstants.getProtocolVersion() : state.protocol();
    }

    public static boolean isVanilla(ServerPlayer player) {
        return STATES.get(player.getUUID()) == null;
    }

    public static IdMapper<BlockState> blockRegistry(ServerPlayer player) {
        final State state = STATES.get(player.getUUID());
        return state == null ? Block.BLOCK_STATE_REGISTRY : state.blockRegistry();
    }

    public static int blockRegistrySize(ServerPlayer player) {
        final State state = STATES.get(player.getUUID());
        return state == null ? Block.BLOCK_STATE_REGISTRY.size() : state.blockRegistrySize();
    }

    /** Installs a ViaVersion-mapped state; pass {@code null} to reset to vanilla. */
    public static void set(ServerPlayer player, int protocol,
                           IdMapper<BlockState> blockRegistry, int blockRegistrySize) {
        if (protocol == SharedConstants.getProtocolVersion() || blockRegistry == null) {
            STATES.remove(player.getUUID());
            return;
        }
        STATES.put(player.getUUID(), new State(protocol, blockRegistry, blockRegistrySize));
    }

    public static void readPalettedContainer(ServerPlayer player, FriendlyByteBuf buffer,
                                             PalettedContainer<BlockState> container) {
        if (isVanilla(player)) {
            container.read(buffer);
            return;
        }
        AxiomViaVersion.readPalettedContainer(buffer, container, protocol(player),
                blockRegistrySize(player));
    }

    public static void writePalettedContainer(ServerPlayer player, FriendlyByteBuf buffer,
                                              PalettedContainer<BlockState> container) {
        if (isVanilla(player)) {
            container.write(buffer);
            return;
        }
        AxiomViaVersion.writePalettedContainer(player, buffer, container);
    }

    public static CompoundTag readNbt(ServerPlayer player, FriendlyByteBuf buffer) {
        if (isVanilla(player)) {
            return buffer.readNbt();
        }
        return AxiomViaVersion.readNbt(buffer, protocol(player));
    }

    public static void writeNbt(ServerPlayer player, FriendlyByteBuf buffer, CompoundTag tag) {
        if (isVanilla(player)) {
            buffer.writeNbt(tag);
            return;
        }
        AxiomViaVersion.writeNbt(buffer, tag, protocol(player));
    }

    public static CompoundTag readRawNbt(ServerPlayer player, byte[] bytes) {
        if (isVanilla(player)) {
            return readVanillaRawNbt(bytes);
        }
        return AxiomViaVersion.readRawNbt(bytes, protocol(player));
    }

    public static byte[] writeRawNbt(ServerPlayer player, CompoundTag tag) {
        if (isVanilla(player)) {
            return writeVanillaRawNbt(tag);
        }
        return AxiomViaVersion.writeRawNbt(tag, protocol(player));
    }

    static CompoundTag readVanillaRawNbt(byte[] bytes) {
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            return NbtIo.read(input, NbtAccounter.create(4 << 20));
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    static byte[] writeVanillaRawNbt(CompoundTag tag) {
        try {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            NbtIo.write(tag, new DataOutputStream(bytes));
            return bytes.toByteArray();
        } catch (IOException error) {
            return new byte[0];
        }
    }
}
