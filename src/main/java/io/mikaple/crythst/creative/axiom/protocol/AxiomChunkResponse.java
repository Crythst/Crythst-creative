package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.CrythstCreative;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/** Minimal Axiom {@code request_chunk_data} responder for loaded chunks. */
public final class AxiomChunkResponse {
    private static final long MIN_POSITION_LONG = AxiomBufferHandler.MIN_POSITION_LONG;

    private AxiomChunkResponse() {
    }

    public static void handle(ServerPlayer player, byte[] data) {
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final long id = buffer.readLong();
            final ResourceKey<Level> key = buffer.readResourceKey(Registries.DIMENSION);
            final boolean sendBlockEntitiesInChunks = buffer.readBoolean()
                    && AxiomPermissions.allowed(player, "axiom.chunk.requestblockentity");
            final ServerLevel level = player.level().getServer().getLevel(key);
            if (level == null || level != player.level()
                    || !AxiomPermissions.allowed(player, "axiom.chunk.request")) {
                sendEmpty(player, id);
                return;
            }

            final Map<Long, Compressed> blockEntities = new LinkedHashMap<>();
            final int blockEntityCount = Math.min(4096, Math.max(0, buffer.readVarInt()));
            for (int i = 0; i < blockEntityCount; i++) {
                final long pos = buffer.readLong();
                if (!sendBlockEntitiesInChunks) {
                    continue;
                }
                final BlockPos blockPos = BlockPos.of(pos);
                final BlockEntity entity = level.getBlockEntity(blockPos);
                if (entity != null) {
                    blockEntities.put(pos, compress(entity.saveWithoutMetadata(level.registryAccess()), player));
                }
            }

            final Map<Long, PalettedContainer<BlockState>> sections = new LinkedHashMap<>();
            final int sectionCount = Math.min(1024, Math.max(0, buffer.readVarInt()));
            for (int i = 0; i < sectionCount; i++) {
                final long packed = buffer.readLong();
                final int sx = BlockPos.getX(packed);
                final int sy = BlockPos.getY(packed);
                final int sz = BlockPos.getZ(packed);
                final LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
                if (chunk == null) {
                    continue;
                }
                final int index = chunk.getSectionIndexFromSectionY(sy);
                if (index < 0 || index >= chunk.getSectionsCount()) {
                    continue;
                }
                final LevelChunkSection section = chunk.getSection(index);
                sections.put(packed, section.hasOnlyAir() ? null : section.getStates());
                if (sendBlockEntitiesInChunks && !section.hasOnlyAir()) {
                    for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                        if ((entry.getKey().getY() >> 4) == sy) {
                            blockEntities.put(entry.getKey().asLong(),
                                    compress(entry.getValue().saveWithoutMetadata(
                                            level.registryAccess()), player));
                        }
                    }
                }
            }
            sendResponse(player, id, blockEntities, sections);
        } catch (RuntimeException | java.io.IOException error) {
            CrythstCreative.LOGGER.warn("Axiom request_chunk_data failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    private static Compressed compress(CompoundTag tag, ServerPlayer player)
            throws java.io.IOException {
        final byte[] original = AxiomClientProtocol.writeRawNbt(player, tag);
        if (original.length == 0) {
            throw new java.io.IOException("Could not encode block entity NBT");
        }
        return new Compressed(original.length, AxiomZstd.compressBlockEntity(original));
    }

    private record Compressed(int originalSize, byte[] compressed) {
    }

    private static void sendEmpty(ServerPlayer player, long id) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeLong(id);
        buffer.writeLong(MIN_POSITION_LONG);
        buffer.writeLong(MIN_POSITION_LONG);
        buffer.writeBoolean(true);
        AxiomActions.send(player, AxiomPayloads.RawS2C.RESPONSE_CHUNK_DATA, buffer);
    }

    private static void sendResponse(ServerPlayer player, long id,
                                     Map<Long, Compressed> blockEntities,
                                     Map<Long, PalettedContainer<BlockState>> sections) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeLong(id);
        for (Map.Entry<Long, Compressed> entry : blockEntities.entrySet()) {
            buffer.writeLong(entry.getKey());
            final Compressed compressed = entry.getValue();
            buffer.writeVarInt(compressed.originalSize());
            buffer.writeByte(0);
            buffer.writeByteArray(compressed.compressed());
        }
        buffer.writeLong(MIN_POSITION_LONG);
        for (Map.Entry<Long, PalettedContainer<BlockState>> entry : sections.entrySet()) {
            buffer.writeLong(entry.getKey());
            final PalettedContainer<BlockState> container = entry.getValue();
            buffer.writeBoolean(container != null);
            if (container != null) {
                AxiomClientProtocol.writePalettedContainer(player, buffer, container);
            }
        }
        buffer.writeLong(MIN_POSITION_LONG);
        buffer.writeBoolean(true);
        AxiomActions.send(player, AxiomPayloads.RawS2C.RESPONSE_CHUNK_DATA, buffer);
    }
}
