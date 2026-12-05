package io.mikaple.crythst.creative.blueprint;

import com.mojang.serialization.Codec;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Writers for the formats Crythst can read: Sponge v3, vanilla structure NBT
 * and Axiom {@code .bp}. Axiom {@code .bp} uses the public Axiom blueprint
 * layout and the vanilla paletted-container codec; no client code is used.
 */
public final class BlueprintWriters {
    private static final int AXIOM_MAGIC = 0xAE5BB36;

    private BlueprintWriters() {
    }

    public static void writeSponge(RegionSnapshot snapshot, Path path, String name, String author)
            throws IOException {
        final CompoundTag root = new CompoundTag();
        root.putInt("Version", 3);
        root.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        root.putInt("Width", snapshot.sizeX());
        root.putInt("Height", snapshot.sizeY());
        root.putInt("Length", snapshot.sizeZ());
        final CompoundTag metadata = new CompoundTag();
        metadata.putString("Name", name);
        metadata.putString("Author", author);
        root.put("Metadata", metadata);

        final Map<BlockState, Integer> palette = new LinkedHashMap<>();
        palette.put(Blocks.AIR.defaultBlockState(), 0);
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    final BlockState state = snapshot.stateAt(x, y, z);
                    palette.computeIfAbsent(state, ignored -> palette.size());
                }
            }
        }
        final CompoundTag paletteTag = new CompoundTag();
        palette.forEach((state, index) ->
                paletteTag.putInt(net.minecraft.commands.arguments.blocks.BlockStateParser
                        .serialize(state), index));
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    writeVarInt(data, palette.get(snapshot.stateAt(x, y, z)));
                }
            }
        }
        final CompoundTag blocks = new CompoundTag();
        blocks.put("Palette", paletteTag);
        blocks.put("Data", new ByteArrayTag(data.toByteArray()));
        blocks.put("BlockEntities", blockEntityList(snapshot, false));
        root.put("Blocks", blocks);
        NbtIo.writeCompressed(root, path);
    }

    public static void writeVanilla(RegionSnapshot snapshot, Path path) throws IOException {
        final CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        final ListTag size = new ListTag();
        size.add(IntTag.valueOf(snapshot.sizeX()));
        size.add(IntTag.valueOf(snapshot.sizeY()));
        size.add(IntTag.valueOf(snapshot.sizeZ()));
        root.put("size", size);

        final Map<BlockState, Integer> palette = new LinkedHashMap<>();
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    palette.computeIfAbsent(snapshot.stateAt(x, y, z), ignored -> palette.size());
                }
            }
        }
        final ListTag paletteTag = new ListTag();
        palette.keySet().forEach(state -> paletteTag.add(NbtUtils.writeBlockState(state)));
        root.put("palette", paletteTag);
        final ListTag blocks = new ListTag();
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    final BlockState state = snapshot.stateAt(x, y, z);
                    if (state.isAir()) {
                        continue;
                    }
                    final CompoundTag entry = new CompoundTag();
                    entry.putInt("state", palette.get(state));
                    final ListTag pos = new ListTag();
                    pos.add(IntTag.valueOf(x));
                    pos.add(IntTag.valueOf(y));
                    pos.add(IntTag.valueOf(z));
                    entry.put("pos", pos);
                    final CompoundTag blockEntity = snapshot.blockEntityAt(x, y, z);
                    if (blockEntity != null) {
                        entry.put("nbt", blockEntity.copy());
                    }
                    blocks.add(entry);
                }
            }
        }
        root.put("blocks", blocks);
        NbtIo.writeCompressed(root, path);
    }

    public static void writeAxiom(RegionSnapshot snapshot, Path path, String name, String author)
            throws IOException {
        final CompoundTag header = new CompoundTag();
        header.putInt("Version", 2);
        header.putString("Name", name == null ? "" : name);
        header.putString("Author", author == null ? "" : author);
        header.put("Tags", new ListTag());
        header.putFloat("ThumbnailYaw", 135.0F);
        header.putFloat("ThumbnailPitch", 30.0F);
        header.putBoolean("LockedThumbnail", false);
        header.putInt("BlockCount", nonAirCount(snapshot));
        header.putBoolean("ContainsAir", containsAir(snapshot));

        final CompoundTag blockData = new CompoundTag();
        blockData.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        final ListTag regions = new ListTag();
        final Codec<PalettedContainer<BlockState>> codec = PalettedContainer.codecRW(
                BlockState.CODEC,
                Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY),
                Blocks.VOID_AIR.defaultBlockState());
        for (int sectionX = 0; sectionX <= (snapshot.sizeX() - 1) >> 4; sectionX++) {
            for (int sectionY = 0; sectionY <= (snapshot.sizeY() - 1) >> 4; sectionY++) {
                for (int sectionZ = 0; sectionZ <= (snapshot.sizeZ() - 1) >> 4; sectionZ++) {
                    final PalettedContainer<BlockState> container = new PalettedContainer<>(
                            Blocks.VOID_AIR.defaultBlockState(),
                            Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                final int wx = sectionX * 16 + x;
                                final int wy = sectionY * 16 + y;
                                final int wz = sectionZ * 16 + z;
                                final BlockState state = wx < snapshot.sizeX()
                                        && wy < snapshot.sizeY() && wz < snapshot.sizeZ()
                                        ? snapshot.stateAt(wx, wy, wz)
                                        : Blocks.VOID_AIR.defaultBlockState();
                                container.set(x, y, z, state);
                            }
                        }
                    }
                    final Tag encoded = codec.encodeStart(NbtOps.INSTANCE, container)
                            .getOrThrow(error -> new IOException("Axiom section encode: " + error));
                    final CompoundTag region = new CompoundTag();
                    region.putInt("X", sectionX);
                    region.putInt("Y", sectionY);
                    region.putInt("Z", sectionZ);
                    region.put("BlockStates", encoded);
                    regions.add(region);
                }
            }
        }
        blockData.put("BlockRegion", regions);
        blockData.put("BlockEntities", blockEntityList(snapshot, true));
        blockData.put("Entities", new ListTag());

        final ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
        NbtIo.write(header, new DataOutputStream(headerBytes));
        final ByteArrayOutputStream blockBytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(blockData, new DataOutputStream(blockBytes));

        try (OutputStream output = Files.newOutputStream(path)) {
            try (DataOutputStream data = new DataOutputStream(output)) {
                data.writeInt(AXIOM_MAGIC);
                data.writeInt(headerBytes.size());
                headerBytes.writeTo(data);
                data.writeInt(0); // thumbnail
                data.writeInt(blockBytes.size());
                blockBytes.writeTo(data);
            }
        }
    }

    private static ListTag blockEntityList(RegionSnapshot snapshot, boolean absolute) {
        final ListTag list = new ListTag();
        snapshot.blockEntities().forEach((local, tag) -> {
            final CompoundTag entry = tag.copy();
            entry.putInt("x", absolute ? local.getX() : local.getX());
            entry.putInt("y", local.getY());
            entry.putInt("z", local.getZ());
            final ListTag pos = new ListTag();
            pos.add(IntTag.valueOf(local.getX()));
            pos.add(IntTag.valueOf(local.getY()));
            pos.add(IntTag.valueOf(local.getZ()));
            entry.put("Pos", pos);
            final String id = tag.getStringOr("id", "");
            if (!id.isEmpty()) {
                entry.putString("Id", id);
            }
            list.add(entry);
        });
        return list;
    }

    private static int nonAirCount(RegionSnapshot snapshot) {
        int count = 0;
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    if (!snapshot.stateAt(x, y, z).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static boolean containsAir(RegionSnapshot snapshot) {
        for (int y = 0; y < snapshot.sizeY(); y++) {
            for (int z = 0; z < snapshot.sizeZ(); z++) {
                for (int x = 0; x < snapshot.sizeX(); x++) {
                    if (snapshot.stateAt(x, y, z).isAir()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void writeVarInt(ByteArrayOutputStream output, int value) {
        while ((value & ~0x7F) != 0) {
            output.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        output.write(value);
    }
}
