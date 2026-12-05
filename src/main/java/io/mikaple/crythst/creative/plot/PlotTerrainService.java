package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.creative.core.config.CreativeConfig;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.pattern.BlockPattern;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Terrain components shared by {@code /plot set} and plot helpers. */
public final class PlotTerrainService {
    private PlotTerrainService() {
    }

    /**
     * Applies one PlotSquared terrain component to a plot. Returns the edit
     * result, or throws {@link IllegalArgumentException} for an unknown
     * component.
     */
    public static EditEngine.Result setComponent(CreativeSession session, ServerLevel level,
                                                 Plot plot, String component,
                                                 BlockPattern pattern) {
        final CreativeConfig.PlotWorld settings = PlotWorld.settings();
        final var bounds = plot.bounds();
        final String name = component == null ? ""
                : component.trim().toLowerCase(Locale.ROOT);
        final List<BlockPos> positions = new ArrayList<>();
        final int limit = Math.max(1, session.blockLimit());

        switch (name) {
            case "floor" -> {
                for (int x = bounds.west(); x <= bounds.east(); x++) {
                    for (int z = bounds.north(); z <= bounds.south(); z++) {
                        positions.add(new BlockPos(x, settings.plotHeight, z));
                        if (positions.size() >= limit) {
                            break;
                        }
                    }
                }
            }
            case "main" -> {
                for (int y = settings.minBuildHeight + 1; y < settings.plotHeight; y++) {
                    for (int x = bounds.west(); x <= bounds.east(); x++) {
                        for (int z = bounds.north(); z <= bounds.south(); z++) {
                            positions.add(new BlockPos(x, y, z));
                            if (positions.size() >= limit) {
                                break;
                            }
                        }
                        if (positions.size() >= limit) {
                            break;
                        }
                    }
                    if (positions.size() >= limit) {
                        break;
                    }
                }
            }
            case "middle" -> positions.add(new BlockPos(
                    (bounds.west() + bounds.east()) / 2, settings.plotHeight,
                    (bounds.north() + bounds.south()) / 2));
            case "air" -> {
                for (int y = settings.plotHeight + 1; y < settings.maxBuildHeight; y++) {
                    for (int x = bounds.west(); x <= bounds.east(); x++) {
                        for (int z = bounds.north(); z <= bounds.south(); z++) {
                            positions.add(new BlockPos(x, y, z));
                            if (positions.size() >= limit) {
                                break;
                            }
                        }
                        if (positions.size() >= limit) {
                            break;
                        }
                    }
                    if (positions.size() >= limit) {
                        break;
                    }
                }
            }
            case "outline" -> {
                for (int x = bounds.west(); x <= bounds.east(); x++) {
                    for (int y = settings.plotHeight; y < settings.maxBuildHeight; y++) {
                        positions.add(new BlockPos(x, y, bounds.north()));
                        positions.add(new BlockPos(x, y, bounds.south()));
                    }
                }
                for (int z = bounds.north() + 1; z < bounds.south(); z++) {
                    for (int y = settings.plotHeight; y < settings.maxBuildHeight; y++) {
                        positions.add(new BlockPos(bounds.west(), y, z));
                        positions.add(new BlockPos(bounds.east(), y, z));
                    }
                }
            }
            case "border" -> positions.addAll(
                    PlotWorld.wallTopPositions(bounds, settings));
            case "wall" -> {
                for (int y = settings.roadHeight + 1; y <= settings.wallHeight; y++) {
                    for (BlockPos pos : PlotWorld.wallTopPositions(bounds, settings)) {
                        positions.add(new BlockPos(pos.getX(), y, pos.getZ()));
                    }
                }
                positions.addAll(PlotWorld.wallTopPositions(bounds, settings));
            }
            case "road" -> {
                final int margin = Math.max(1, settings.roadWidth + 1);
                for (int x = bounds.west() - margin; x <= bounds.east() + margin; x++) {
                    for (int z = bounds.north() - margin; z <= bounds.south() + margin; z++) {
                        if (x >= bounds.west() && x <= bounds.east()
                                && z >= bounds.north() && z <= bounds.south()) {
                            continue;
                        }
                        if (PlotWorld.kindAtWorld(x, z, settings) == PlotWorld.Kind.ROAD) {
                            positions.add(new BlockPos(x, settings.roadHeight, z));
                            if (positions.size() >= limit) {
                                break;
                            }
                        }
                    }
                    if (positions.size() >= limit) {
                        break;
                    }
                }
            }
            case "all" -> {
                for (int y = settings.minBuildHeight + 1; y < settings.maxBuildHeight; y++) {
                    for (int x = bounds.west(); x <= bounds.east(); x++) {
                        for (int z = bounds.north(); z <= bounds.south(); z++) {
                            positions.add(new BlockPos(x, y, z));
                            if (positions.size() >= limit) {
                                break;
                            }
                        }
                        if (positions.size() >= limit) {
                            break;
                        }
                    }
                    if (positions.size() >= limit) {
                        break;
                    }
                }
            }
            default -> throw new IllegalArgumentException("Unknown component: " + component);
        }

        return EditEngine.applyPositions(session, level, positions, pattern, null, limit,
                "plot set " + name);
    }

    /**
     * Sets the biome of every chunk column touched by the plot. Returns the
     * number of changed chunks.
     */
    public static int setBiome(ServerLevel level, Plot plot, String biomeId) {
        final Identifier id = Identifier.tryParse(biomeId == null ? "" : biomeId.trim());
        if (id == null) {
            throw new IllegalArgumentException("Unknown biome: " + biomeId);
        }
        final ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, id);
        final Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME)
                .get(key)
                .orElseThrow(() -> new IllegalArgumentException("Unknown biome: " + biomeId));

        final var bounds = plot.bounds();
        final List<LevelChunk> chunks = new ArrayList<>();
        for (int chunkX = bounds.chunkMinX(); chunkX <= bounds.chunkMaxX(); chunkX++) {
            for (int chunkZ = bounds.chunkMinZ(); chunkZ <= bounds.chunkMaxZ(); chunkZ++) {
                final LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                final LevelChunkSection[] sections = chunk.getSections();
                for (int index = 0; index < sections.length; index++) {
                    final LevelChunkSection section = sections[index];
                    if (section == null) {
                        continue;
                    }
                    section.fillBiomesFromNoise((x, y, z) -> biome,
                            chunk.getPos().getMinBlockX(),
                            chunk.getSectionYFromSectionIndex(index) * 16,
                            chunk.getPos().getMinBlockZ());
                }
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        }
        if (!chunks.isEmpty()) {
            final var packet = net.minecraft.network.protocol.game
                    .ClientboundChunksBiomesPacket.forChunks(chunks);
            final java.util.Set<ServerPlayer> players = new java.util.LinkedHashSet<>();
            for (LevelChunk chunk : chunks) {
                players.addAll(level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false));
            }
            for (ServerPlayer player : players) {
                player.connection.send(packet);
            }
        }
        return chunks.size();
    }

    /** The configured default biome id for new plots. */
    public static String defaultBiome() {
        return PlotWorld.settings().biome;
    }

    /** Convenience wrapper for code that wants a plain block state pattern. */
    public static BlockPattern pattern(BlockState state) {
        return BlockPattern.of(state);
    }
}
