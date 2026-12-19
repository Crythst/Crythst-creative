package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.session.CreativeSessions;
import io.mikaple.crythst.creative.plot.PlotProtection;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Handlers for Axiom's non-entity player/world actions. */
public final class AxiomActions {
    private static final Set<UUID> NO_PHYSICAL_TRIGGER = ConcurrentHashMap.newKeySet();

    private AxiomActions() {
    }

    public static boolean noPhysicalTrigger(UUID uuid) {
        return NO_PHYSICAL_TRIGGER.contains(uuid);
    }

    public static void clear(UUID uuid) {
        NO_PHYSICAL_TRIGGER.remove(uuid);
    }

    public static void setBlock(ServerPlayer player, byte[] data) {
        if (!canBuild(player)) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final int count = Math.min(1_000_000, Math.max(0, buffer.readVarInt()));
            final List<BlockChange> changes = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                final BlockPos pos = buffer.readBlockPos();
                final BlockState state = AxiomClientProtocol.blockRegistry(player).byIdOrThrow(buffer.readVarInt());
                if (player.level().isOutsideBuildHeight(pos)
                        || !PlotProtection.canModifyBlock(player, player.level(), pos)) {
                    continue;
                }
                changes.add(new BlockChange(pos, state, null, null));
            }
            final boolean updateNeighbors = buffer.readBoolean();
            if (updateNeighbors) {
                final int preventCount = Math.min(4096, Math.max(0, buffer.readVarInt()));
                for (int i = 0; i < preventCount; i++) {
                    buffer.readBlockPos();
                }
            }
            buffer.readVarInt(); // reason
            buffer.readBoolean(); // breaking
            BlockHitResult.STREAM_CODEC.decode(buffer);
            buffer.readEnum(InteractionHand.class);
            final int sequenceId = buffer.readVarInt();
            if (sequenceId >= 0) {
                player.connection.ackBlockChangesUpTo(sequenceId);
            }
            if (!changes.isEmpty()) {
                final var options = io.mikaple.crythst.api.world.WorldEditOptions.defaults()
                        .withApplyNeighborUpdates(updateNeighbors);
                EditEngine.applyChanges(CreativeSessions.get(player), player.level(), changes,
                        changes.size(), 0, false, "axiom set_block", options);
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom set_block failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    public static void setGamemode(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.player.gamemode")) {
            return;
        }
        if (data.length < 1) {
            return;
        }
        final GameType type = GameType.byId(data[0] & 0xFF);
        if (type != null) {
            player.setGameMode(type);
        }
    }

    public static void setFlySpeed(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.player.speed") || data.length < 4) {
            return;
        }
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        final float speed = Math.clamp(buffer.readFloat(), -1.0F, 1.0F);
        player.getAbilities().setFlyingSpeed(speed);
        player.onUpdateAbilities();
    }

    public static void teleport(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.player.teleport")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final ResourceKey<Level> key = buffer.readResourceKey(Registries.DIMENSION);
            final double x = buffer.readDouble();
            final double y = buffer.readDouble();
            final double z = buffer.readDouble();
            final float yRot = buffer.readFloat();
            final float xRot = buffer.readFloat();
            final ServerLevel level = player.level().getServer().getLevel(key);
            if (level != null) {
                player.teleportTo(level, x, y, z, Set.<Relative>of(), yRot, xRot, true);
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom teleport failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    public static void setWorldTime(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.world.time")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final ResourceKey<Level> key = buffer.readResourceKey(Registries.DIMENSION);
            final Integer time = buffer.readBoolean() ? buffer.readInt() : null;
            final Boolean freeze = buffer.readBoolean() ? buffer.readBoolean() : null;
            if (!key.equals(player.level().dimension())) {
                return;
            }
            final var clock = player.level().dimensionType().defaultClock().orElse(null);
            if (clock == null) {
                return;
            }
            if (time != null) {
                player.level().clockManager().setTotalTicks(clock, time);
            }
            if (freeze != null) {
                player.level().clockManager().setPaused(clock, freeze);
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom set_world_time failed for {}",
                    player.getScoreboardName(), error);
        }
    }

    public static void setNoPhysicalTrigger(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.player.nophysicaltrigger")) {
            return;
        }
        if (data.length < 1) {
            return;
        }
        final boolean enabled = data[0] != 0;
        if (enabled) {
            NO_PHYSICAL_TRIGGER.add(player.getUUID());
        } else {
            NO_PHYSICAL_TRIGGER.remove(player.getUUID());
        }
    }

    public static void setWorldProperty(ServerPlayer player, byte[] data) {
        if (!AxiomPermissions.allowed(player, "axiom.world.property")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            buffer.readIdentifier();
            buffer.readVarInt();
            buffer.readByteArray();
            final int updateId = buffer.readVarInt();
            final FriendlyByteBuf ack = new FriendlyByteBuf(Unpooled.buffer());
            ack.writeVarInt(updateId);
            send(player, AxiomPayloads.RawS2C.ACK_WORLD_PROPERTIES, ack);
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.debug("Axiom world property packet ignored", error);
        }
    }

    public static void sendRestrictions(ServerPlayer player) {
        final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        final boolean all = AxiomPermissions.hasAll(player);
        final boolean restricted = !all && !AxiomPermissions.allowed(player, "axiom.use");
        buffer.writeVarInt(all || !restricted ? 1 : 0);
        if (all) {
            buffer.writeUtf("axiom.all");
        } else if (!restricted) {
            // Axiom's internal name for the DEFAULT permission root is
            // "axiom.*"; "axiom.default" is only the server-side Lua/Crythst
            // permission node and is unknown to the client.
            buffer.writeUtf("axiom.*");
        }
        buffer.writeVarInt(restricted ? 1 : 0);
        if (restricted) {
            buffer.writeUtf("axiom.all");
        }
        buffer.writeInt(all ? 256 : restricted ? 0 : 64);
        buffer.writeVarInt(0);
        send(player, AxiomPayloads.RawS2C.RESTRICTIONS, buffer);
        sendDispatch(player, 1024, 20480);
    }

    /** Replenishes the client's dispatch budget. {@code add} is clamped by {@code max}. */
    public static void sendDispatch(ServerPlayer player, int add, int max) {
        final FriendlyByteBuf dispatch = new FriendlyByteBuf(Unpooled.buffer());
        dispatch.writeVarInt(add);
        dispatch.writeVarInt(max);
        send(player, AxiomPayloads.RawS2C.UPDATE_DISPATCH, dispatch);
    }

    public static void send(ServerPlayer player,
                            CustomPacketPayload.Type<AxiomPayloads.RawS2C> type,
                            FriendlyByteBuf buffer) {
        final byte[] bytes = ByteBufUtil.getBytes(buffer);
        // AxiomPayloads.RawS2C.codec(type) supplies the correct payload type.
        send(player, type, bytes);
    }

    public static void send(ServerPlayer player,
                            CustomPacketPayload.Type<AxiomPayloads.RawS2C> type, byte[] bytes) {
        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, type)) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                    new AxiomPayloads.RawS2C(type, bytes));
        }
    }

    private static boolean canBuild(ServerPlayer player) {
        return CreativeDimensions.isEnabled(player.level())
                && AxiomPermissions.allowed(player, "axiom.build.place");
    }
}
