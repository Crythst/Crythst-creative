package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import io.mikaple.crythst.creative.plot.PlotProtection;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;

/**
 * Axiom {@code tick_blocks} and {@code fix_area} handlers.
 *
 * <p>Both packets share Axiom's target descriptor: a dimension followed by
 * either a {@code PositionSet} (type 0) or a two-corner AABB (type 1). Targets
 * are re-checked against the build height and plot protection before any edit.
 * {@code tick_blocks} ticks fluids and liquid blocks, then applies neighbour
 * shape updates through the shared edit/history path; {@code fix_area} only
 * applies neighbour shape updates.</p>
 */
public final class AxiomBlockActions {
    private static final int MAX_POSITIONS = 1_048_576;
    private static final int MAX_POSITION_SET_CHUNKS = 65_536;

    private AxiomBlockActions() {
    }

    public static void tickBlocks(ServerPlayer player, byte[] data) {
        if (!CreativeDimensions.isEnabled(player.level())
                || !AxiomPermissions.allowed(player, "axiom.build_dangerous.tick")) {
            return;
        }
        try {
            handle(player, data, true, "axiom tick_blocks");
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom tick_blocks failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    public static void fixArea(ServerPlayer player, byte[] data) {
        if (!CreativeDimensions.isEnabled(player.level())
                || !AxiomPermissions.allowed(player, "axiom.build_dangerous.fix_area")) {
            return;
        }
        try {
            handle(player, data, false, "axiom fix_area");
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom fix_area failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    private static void handle(ServerPlayer player, byte[] data, boolean tick, String description) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        final ResourceKey<Level> dimension = buffer.readResourceKey(Registries.DIMENSION);
        if (!dimension.equals(player.level().dimension())) {
            return;
        }
        final byte type = buffer.readByte();
        final List<BlockPos> positions;
        if (type == 0) {
            positions = readPositionSet(buffer, MAX_POSITIONS);
        } else if (type == 1) {
            positions = readArea(buffer, MAX_POSITIONS);
        } else {
            return;
        }
        if (positions.isEmpty()) {
            return;
        }
        apply(player, positions, tick, description);
    }

    /** Reads Axiom's section bitset format. Package-visible for tests. */
    static List<BlockPos> readPositionSet(FriendlyByteBuf buffer, int maximum) {
        final int chunkCount = Math.min(MAX_POSITION_SET_CHUNKS,
                Math.max(0, buffer.readVarInt()));
        final List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < chunkCount && positions.size() < maximum; i++) {
            final long sectionKey = buffer.readLong();
            final int chunkX = BlockPos.getX(sectionKey);
            final int chunkY = BlockPos.getY(sectionKey);
            final int chunkZ = BlockPos.getZ(sectionKey);
            final boolean validSection = Math.abs(chunkX) <= 2_097_152
                    && Math.abs(chunkY) <= 2_097_152
                    && Math.abs(chunkZ) <= 2_097_152;
            final int sectionX = chunkX * 16;
            final int sectionY = chunkY * 16;
            final int sectionZ = chunkZ * 16;
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 16; y++) {
                    final int bits = buffer.readShort() & 0xFFFF;
                    if (!validSection || bits == 0) {
                        continue;
                    }
                    for (int x = 0; x < 16; x++) {
                        if ((bits & (1 << x)) == 0) {
                            continue;
                        }
                        if (positions.size() >= maximum) {
                            return positions;
                        }
                        positions.add(new BlockPos(sectionX + x, sectionY + y,
                                sectionZ + z));
                    }
                }
            }
        }
        return positions;
    }

    private static List<BlockPos> readArea(FriendlyByteBuf buffer, int maximum) {
        final BlockPos first = buffer.readBlockPos();
        final BlockPos second = buffer.readBlockPos();
        final int minX = Math.min(first.getX(), second.getX());
        final int minY = Math.min(first.getY(), second.getY());
        final int minZ = Math.min(first.getZ(), second.getZ());
        final int maxX = Math.max(first.getX(), second.getX());
        final int maxY = Math.max(first.getY(), second.getY());
        final int maxZ = Math.max(first.getZ(), second.getZ());
        final List<BlockPos> positions = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (positions.size() >= maximum) {
                        CrythstCreative.LOGGER.warn(
                                "Axiom area edit truncated at {} positions", maximum);
                        return positions;
                    }
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        return positions;
    }

    private static void apply(ServerPlayer player, List<BlockPos> positions, boolean tick,
                              String description) {
        final ServerLevel level = player.level();
        final CreativeSession session = CreativeSessions.get(player);
        final int limit = Math.min(MAX_POSITIONS, session.blockLimit());
        final List<BlockChange> changes = new ArrayList<>();
        long visited = 0;
        long skipped = 0;
        boolean limited = false;
        for (BlockPos pos : positions) {
            if (visited >= limit) {
                limited = true;
                break;
            }
            if (level.isOutsideBuildHeight(pos)) {
                skipped++;
                continue;
            }
            if (!PlotProtection.canModifyBlock(player, level, pos)) {
                skipped++;
                continue;
            }
            visited++;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (tick) {
                final FluidState fluid = state.getFluidState();
                if (!fluid.isEmpty()) {
                    fluid.tick(level, pos, state);
                }
                if (state.getBlock() instanceof LiquidBlock) {
                    // LiquidBlock ticks are public on BlockStateBase. This is
                    // the same targeted behaviour as AxiomPaper.
                    state.tick(level, pos, level.getRandom());
                }
                // Fluid/block ticking may have replaced the state.
                state = level.getBlockState(pos);
                if (state.isAir()) {
                    continue;
                }
            }
            final BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
            if (!updated.equals(state)) {
                changes.add(new BlockChange(pos, updated, null, state));
            }
        }
        if (changes.isEmpty()) {
            return;
        }
        final EditEngine.Result result = EditEngine.applyChanges(session, level, changes,
                visited, skipped, limited, description);
        CrythstCreative.LOGGER.debug("Axiom block action {}: {}",
                player.getScoreboardName(), result.summary());
    }
}
