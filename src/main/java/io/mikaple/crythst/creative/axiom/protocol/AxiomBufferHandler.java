package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import io.mikaple.crythst.creative.plot.PlotProtection;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decodes Axiom {@code set_buffer} into the shared edit/history path.
 *
 * <p>Axiom uses {@code VOID_AIR} as its "empty cell / no change" sentinel;
 * regular air states are real edits. Block entities use the shared Axiom zstd
 * dictionary.</p>
 */
public final class AxiomBufferHandler {
    public static final long MIN_POSITION_LONG = BlockPos.asLong(-33554432, -2048, -33554432);
    private static final int MAX_CHANGES = 1_000_000;

    private AxiomBufferHandler() {
    }

    public static void handle(ServerPlayer player, byte[] data) {
        if (!CreativeDimensions.isEnabled(player.level())) {
            return;
        }
        if (!AxiomPermissions.allowed(player, "axiom.build.section")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final ResourceKey<Level> dimension = buffer.readResourceKey(Registries.DIMENSION);
            buffer.readUUID();
            final byte type = buffer.readByte();
            if (type != 0) {
                return;
            }
            if (!dimension.equals(player.level().dimension())) {
                return;
            }
            final List<Section> sections = readSections(player, buffer);
            buffer.readVarInt(); // client dispatch budget; we always use the server thread
            apply(player, sections);
        } catch (RuntimeException | IOException error) {
            CrythstCreative.LOGGER.warn("Axiom set_buffer failed for {}", player.getScoreboardName(),
                    error);
        }
    }

    private static List<Section> readSections(ServerPlayer player, FriendlyByteBuf buffer) throws IOException {
        final List<Section> sections = new ArrayList<>();
        while (true) {
            final long packed = buffer.readLong();
            if (packed == MIN_POSITION_LONG) {
                break;
            }
            final int sectionX = BlockPos.getX(packed);
            final int sectionY = BlockPos.getY(packed);
            final int sectionZ = BlockPos.getZ(packed);
            final PalettedContainer<BlockState> container = new PalettedContainer<>(
                    Blocks.VOID_AIR.defaultBlockState(),
                    Strategy.createForBlockStates(AxiomClientProtocol.blockRegistry(player)));
            AxiomClientProtocol.readPalettedContainer(player, buffer, container);
            final int count = Math.min(4096, Math.max(0, buffer.readVarInt()));
            final Map<Integer, CompoundTag> blockEntities = new HashMap<>();
            for (int i = 0; i < count; i++) {
                final int offset = buffer.readShort() & 0xFFFF;
                final int originalSize = buffer.readVarInt();
                final byte dictionary = buffer.readByte();
                final byte[] compressed = buffer.readByteArray();
                if (dictionary != 0 || originalSize <= 0 || originalSize > 4 << 20) {
                    continue;
                }
                try {
                    final byte[] nbt = AxiomZstd.decompressBlockEntity(compressed, originalSize);
                    final CompoundTag tag = AxiomClientProtocol.readRawNbt(player, nbt);
                    if (tag == null) {
                        continue;
                    }
                    tag.remove("x");
                    tag.remove("y");
                    tag.remove("z");
                    tag.remove("id");
                    blockEntities.put(offset, tag);
                } catch (RuntimeException error) {
                    CrythstCreative.LOGGER.debug("Skipping Axiom block entity at section {}:{}:{}",
                            sectionX, sectionY, sectionZ, error);
                }
            }
            sections.add(new Section(sectionX, sectionY, sectionZ, container, blockEntities));
        }
        return sections;
    }

    private static void apply(ServerPlayer player, List<Section> sections) {
        final ServerLevel level = player.level();
        final int minY = level.getMinY();
        final int maxY = level.getMaxY();
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        long skipped = 0;
        for (Section section : sections) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        final BlockState state = section.container.get(x, y, z);
                        if (state == Blocks.VOID_AIR.defaultBlockState()) {
                            continue;
                        }
                        visited++;
                        final int worldX = section.x * 16 + x;
                        final int worldY = section.y * 16 + y;
                        final int worldZ = section.z * 16 + z;
                        if (worldY < minY || worldY > maxY) {
                            skipped++;
                            continue;
                        }
                        if (!PlotProtection.canModifyBlock(player, level,
                                new BlockPos(worldX, worldY, worldZ))) {
                            skipped++;
                            continue;
                        }
                        final int offset = x | (y << 4) | (z << 8);
                        final CompoundTag blockEntity = section.blockEntities.get(offset);
                        changes.add(new BlockChange(new BlockPos(worldX, worldY, worldZ),
                                state, blockEntity, null));
                        if (changes.size() >= MAX_CHANGES) {
                            break;
                        }
                    }
                }
            }
        }
        if (changes.isEmpty()) {
            return;
        }
        final EditEngine.Result result = EditEngine.applyChanges(
                CreativeSessions.get(player), level, changes, visited, skipped,
                changes.size() >= MAX_CHANGES, "axiom set_buffer");
        CrythstCreative.LOGGER.debug("Axiom set_buffer {}: {}", player.getScoreboardName(),
                result.summary());
    }

    private record Section(int x, int y, int z, PalettedContainer<BlockState> container,
                           Map<Integer, CompoundTag> blockEntities) {
    }
}
