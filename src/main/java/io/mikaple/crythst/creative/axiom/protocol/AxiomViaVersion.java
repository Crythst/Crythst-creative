package io.mikaple.crythst.creative.axiom.protocol;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.MappingData;
import com.viaversion.viaversion.api.data.Mappings;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.types.chunk.PaletteType1_18;
import com.viaversion.viaversion.api.type.types.chunk.PaletteType1_21_5;
import io.mikaple.crythst.creative.CrythstCreative;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.IdMapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional ViaVersion bridge for Axiom custom payloads.
 *
 * <p>Loaded only when the {@code viaversion} mod is present. It builds the
 * client-version block-state registry via ViaVersion's protocol path and
 * converts paletted containers / NBT between the client protocol and the
 * server protocol.</p>
 */
public final class AxiomViaVersion {
    private static final int NAMED_COMPOUND_TAG_CHANGE_VERSION = 764; // 1.20.2
    private static final BlockState EMPTY_STATE = Blocks.VOID_AIR.defaultBlockState();
    private static final Map<Long, Type<DataPalette>> PALETTE_TYPES = new ConcurrentHashMap<>();

    private AxiomViaVersion() {
    }

    /**
     * Prepares a ViaVersion-mapped block registry for this player. On failure
     * the player is left on vanilla protocol state.
     */
    public static boolean prepare(ServerPlayer player, int clientProtocol) {
        final int serverProtocol = SharedConstants.getProtocolVersion();
        if (clientProtocol == serverProtocol) {
            AxiomClientProtocol.set(player, serverProtocol, null, 0);
            return true;
        }
        try {
            final List<ProtocolPathEntry> path = Via.getManager().getProtocolManager()
                    .getProtocolPath(clientProtocol, serverProtocol);
            if (path == null) {
                CrythstCreative.LOGGER.warn(
                        "Axiom ViaVersion: no protocol path from {} to {}",
                        clientProtocol, serverProtocol);
                return false;
            }
            IdMapper<BlockState> mapped = Block.BLOCK_STATE_REGISTRY;
            int clientSize = mapped.size();
            for (int i = path.size() - 1; i >= 0; i--) {
                final ProtocolPathEntry entry = path.get(i);
                final MappingData mappingData = entry.protocol().getMappingData();
                if (mappingData == null) {
                    // Minor protocol steps such as 26.4.1 <-> 26.4 can be
                    // packet-only changes with no registry/block-state
                    // mappings. Treat them as an identity block-state step.
                    continue;
                }
                final Mappings blockStateMappings = mappingData.getBlockStateMappings();
                if (blockStateMappings == null) {
                    // Some protocols have other mappings but do not alter
                    // block states; keep the current registry unchanged.
                    continue;
                }
                mapped = applyMappings(mapped, blockStateMappings);
                clientSize = blockStateMappings.mappedSize();
            }
            AxiomClientProtocol.set(player, clientProtocol, mapped, clientSize);
            return true;
        } catch (Throwable error) {
            CrythstCreative.LOGGER.warn(
                    "Axiom ViaVersion: could not prepare protocol {} for {}",
                    clientProtocol, player.getScoreboardName(), error);
            AxiomClientProtocol.set(player, serverProtocol, null, 0);
            return false;
        }
    }

    private static IdMapper<BlockState> applyMappings(IdMapper<BlockState> registry,
                                                       Mappings mappings) {
        final IdMapper<BlockState> mapped = new IdMapper<>();
        final int size = mappings.mappedSize();
        for (int i = 0; i < size; i++) {
            mapped.addMapping(EMPTY_STATE, i);
        }
        for (int i = registry.size() - 1; i >= 0; i--) {
            final BlockState state = registry.byId(i);
            if (state != null) {
                final int newId = mappings.getNewId(i);
                if (newId >= 0) {
                    mapped.addMapping(state, newId);
                }
            }
        }
        final int emptyId = mappings.getNewId(registry.getId(EMPTY_STATE));
        if (emptyId >= 0) {
            mapped.addMapping(EMPTY_STATE, emptyId);
        }
        return mapped;
    }

    public static void readPalettedContainer(FriendlyByteBuf buffer,
                                             PalettedContainer<BlockState> container,
                                             int clientProtocol, int clientRegistrySize) {
        final int serverProtocol = SharedConstants.getProtocolVersion();
        final Type<DataPalette> from = paletteType(clientProtocol, clientRegistrySize);
        final Type<DataPalette> to = paletteType(serverProtocol,
                Block.BLOCK_STATE_REGISTRY.size());
        if (from == to) {
            container.read(buffer);
            return;
        }
        final FriendlyByteBuf converted = new FriendlyByteBuf(Unpooled.buffer());
        to.write(converted, from.read(buffer));
        container.read(converted);
    }

    public static void writePalettedContainer(ServerPlayer player, FriendlyByteBuf buffer,
                                              PalettedContainer<BlockState> container) {
        final int clientProtocol = AxiomClientProtocol.protocol(player);
        final IdMapper<BlockState> clientRegistry = AxiomClientProtocol.blockRegistry(player);
        final BlockState fallback = clientRegistry.getId(Blocks.AIR.defaultBlockState()) >= 0
                ? Blocks.AIR.defaultBlockState() : EMPTY_STATE;
        final PalettedContainer<BlockState> clientContainer = new PalettedContainer<>(
                fallback, Strategy.createForBlockStates(clientRegistry));
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = container.get(x, y, z);
                    if (clientRegistry.getId(state) < 0) {
                        state = fallback;
                    }
                    clientContainer.set(x, y, z, state);
                }
            }
        }
        final FriendlyByteBuf serverBytes = new FriendlyByteBuf(Unpooled.buffer());
        clientContainer.write(serverBytes);
        final Type<DataPalette> from = paletteType(SharedConstants.getProtocolVersion(),
                Block.BLOCK_STATE_REGISTRY.size());
        final Type<DataPalette> to = paletteType(clientProtocol,
                AxiomClientProtocol.blockRegistrySize(player));
        to.write(buffer, from.read(serverBytes));
    }

    private static Type<DataPalette> paletteType(int protocol, int registrySize) {
        final int bits = globalPaletteBits(registrySize);
        final long key = ((long) protocol << 8) | bits;
        return PALETTE_TYPES.computeIfAbsent(key, ignored -> protocol >= 770
                ? new PaletteType1_21_5(PaletteType.BLOCKS, bits)
                : new PaletteType1_18(PaletteType.BLOCKS, bits));
    }

    private static int globalPaletteBits(int registrySize) {
        final int size = Math.max(1, registrySize);
        final int bits = 32 - Integer.numberOfLeadingZeros(Math.max(1, size - 1));
        return Math.max(4, bits);
    }

    public static net.minecraft.nbt.CompoundTag readNbt(FriendlyByteBuf buffer,
                                                        int clientProtocol) {
        final Type<CompoundTag> from = tagType(clientProtocol);
        final Type<CompoundTag> to = tagType(SharedConstants.getProtocolVersion());
        if (from == to) {
            return buffer.readNbt();
        }
        final FriendlyByteBuf converted = new FriendlyByteBuf(Unpooled.buffer());
        to.write(converted, from.read(buffer));
        return converted.readNbt();
    }

    public static void writeNbt(FriendlyByteBuf buffer, net.minecraft.nbt.CompoundTag tag,
                                int clientProtocol) {
        final Type<CompoundTag> serverType = tagType(SharedConstants.getProtocolVersion());
        final Type<CompoundTag> clientType = tagType(clientProtocol);
        if (serverType == clientType) {
            buffer.writeNbt(tag);
            return;
        }
        final FriendlyByteBuf serverBytes = new FriendlyByteBuf(Unpooled.buffer());
        serverBytes.writeNbt(tag);
        clientType.write(buffer, serverType.read(serverBytes));
    }

    public static net.minecraft.nbt.CompoundTag readRawNbt(byte[] bytes, int clientProtocol) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        return readNbt(buffer, clientProtocol);
    }

    public static byte[] writeRawNbt(net.minecraft.nbt.CompoundTag tag, int clientProtocol) {
        final Type<CompoundTag> serverType = tagType(SharedConstants.getProtocolVersion());
        final Type<CompoundTag> clientType = tagType(clientProtocol);
        if (serverType == clientType) {
            return AxiomClientProtocol.writeVanillaRawNbt(tag);
        }
        try {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.write(tag, new DataOutputStream(bytes));
            final FriendlyByteBuf serverBytes = new FriendlyByteBuf(
                    Unpooled.wrappedBuffer(bytes.toByteArray()));
            final io.netty.buffer.ByteBuf out = Unpooled.buffer();
            clientType.write(out, serverType.read(serverBytes));
            return ByteBufUtil.getBytes(out);
        } catch (IOException error) {
            return new byte[0];
        }
    }

    private static Type<CompoundTag> tagType(int protocol) {
        if (protocol < NAMED_COMPOUND_TAG_CHANGE_VERSION) {
            return com.viaversion.viaversion.api.type.Types.NAMED_COMPOUND_TAG;
        }
        return com.viaversion.viaversion.api.type.Types.COMPOUND_TAG;
    }
}
