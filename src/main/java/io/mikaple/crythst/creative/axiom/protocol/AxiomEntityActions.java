package io.mikaple.crythst.creative.axiom.protocol;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.permission.CreativePermissions;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Basic Axiom entity spawn/manipulate/delete/data handlers. */
public final class AxiomEntityActions {
    private static final Rotation[] ROTATIONS = Rotation.values();
    private static final int MAX_ENTRIES = 4096;

    private AxiomEntityActions() {
    }

    public static void requestData(ServerPlayer player, byte[] data) {
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final long id = buffer.readLong();
            final Map<UUID, CompoundTag> result = new LinkedHashMap<>();
            if (CreativePermissions.allowed(player, "axiom.entity.requestdata")) {
                final int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
                for (int i = 0; i < count; i++) {
                    final UUID uuid = buffer.readUUID();
                    final Entity entity = player.level().getEntity(uuid);
                    if (entity == null || entity instanceof Player) {
                        continue;
                    }
                    final TagValueOutput output = TagValueOutput.createWithContext(
                            ProblemReporter.DISCARDING, entity.registryAccess());
                    if (entity.save(output)) {
                        result.put(uuid, output.buildResult());
                    }
                }
            }
            final FriendlyByteBuf response = new FriendlyByteBuf(Unpooled.buffer());
            response.writeLong(id);
            response.writeBoolean(true);
            response.writeVarInt(result.size());
            for (Map.Entry<UUID, CompoundTag> entry : result.entrySet()) {
                response.writeUUID(entry.getKey());
                response.writeNbt(entry.getValue());
            }
            AxiomActions.send(player, AxiomPayloads.RawS2C.RESPONSE_ENTITY_DATA, response);
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom request_entity_data failed", error);
        }
    }

    public static void delete(ServerPlayer player, byte[] data) {
        if (!CreativePermissions.allowed(player, "axiom.entity.delete")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
            for (int i = 0; i < count; i++) {
                final Entity entity = player.level().getEntity(buffer.readUUID());
                if (entity == null || entity instanceof Player
                        || entity.hasPassenger(passenger -> passenger instanceof Player)) {
                    continue;
                }
                entity.remove(Entity.RemovalReason.DISCARDED);
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom delete_entity failed", error);
        }
    }

    public static void spawn(ServerPlayer player, byte[] data) {
        if (!CreativePermissions.allowed(player, "axiom.entity.spawn")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
            final ServerLevel level = player.level();
            for (int i = 0; i < count; i++) {
                final UUID uuid = buffer.readUUID();
                final double x = buffer.readDouble();
                final double y = buffer.readDouble();
                final double z = buffer.readDouble();
                final float yaw = buffer.readFloat();
                final float pitch = buffer.readFloat();
                final UUID copyFrom = buffer.readBoolean() ? buffer.readUUID() : null;
                CompoundTag tag = buffer.readNbt();
                if (tag == null) {
                    tag = new CompoundTag();
                }
                if (copyFrom != null) {
                    final Entity source = level.getEntity(copyFrom);
                    if (source != null) {
                        final TagValueOutput output = TagValueOutput.createWithContext(
                                ProblemReporter.DISCARDING, source.registryAccess());
                        if (source.saveAsPassenger(output)) {
                            final CompoundTag saved = output.buildResult();
                            saved.remove("Dimension");
                            tag = tag.merge(saved);
                        }
                    }
                }
                AxiomNbtSanitizer.sanitizeEntity(tag);
                if (!tag.contains("id") || level.getEntity(uuid) != null) {
                    continue;
                }
                final CompoundTag finalTag = tag;
                final Entity entity = EntityType.loadEntityRecursive(finalTag, level,
                        new EntitySpawnRequest(EntitySpawnReason.COMMAND, true), spawned -> {
                            spawned.setUUID(uuid);
                            rotateHanging(spawned, yaw);
                            spawned.snapTo(x, y, z, yaw, pitch);
                            spawned.setYHeadRot(yaw);
                            return spawned;
                        });
                if (entity != null) {
                    level.tryAddFreshEntityWithPassengers(entity);
                }
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom spawn_entity failed", error);
        }
    }

    public static void manipulate(ServerPlayer player, byte[] data) {
        if (!CreativePermissions.allowed(player, "axiom.entity.manipulate")) {
            return;
        }
        try {
            final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            final int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
            final ServerLevel level = player.level();
            for (int i = 0; i < count; i++) {
                final UUID uuid = buffer.readUUID();
                final int flags = buffer.readByte();
                final Set<Relative> relative = flags >= 0 ? Relative.unpack(flags) : Set.of();
                double x = 0;
                double y = 0;
                double z = 0;
                float yaw = 0;
                float pitch = 0;
                final boolean hasPosition = flags >= 0;
                if (hasPosition) {
                    x = buffer.readDouble();
                    y = buffer.readDouble();
                    z = buffer.readDouble();
                    yaw = buffer.readFloat();
                    pitch = buffer.readFloat();
                }
                final CompoundTag merge = buffer.readNbt();
                final int passengerMode = buffer.readVarInt();
                final List<UUID> passengers = new ArrayList<>();
                if (passengerMode == 2 || passengerMode == 3) {
                    final int n = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
                    for (int j = 0; j < n; j++) {
                        passengers.add(buffer.readUUID());
                    }
                }
                final Entity entity = level.getEntity(uuid);
                if (entity == null || entity instanceof Player
                        || entity.hasPassenger(passenger -> passenger instanceof Player)) {
                    continue;
                }
                if (merge != null && !merge.isEmpty()) {
                    AxiomNbtSanitizer.sanitizeEntity(merge);
                    final TagValueOutput output = TagValueOutput.createWithContext(
                            ProblemReporter.DISCARDING, entity.registryAccess());
                    entity.saveWithoutId(output);
                    final CompoundTag current = output.buildResult();
                    mergeInto(current, merge);
                    entity.load(TagValueInput.create(ProblemReporter.DISCARDING,
                            entity.registryAccess(), current));
                }
                if (hasPosition) {
                    final double nx = relative.contains(Relative.X) ? entity.getX() + x : x;
                    final double ny = relative.contains(Relative.Y) ? entity.getY() + y : y;
                    final double nz = relative.contains(Relative.Z) ? entity.getZ() + z : z;
                    final float nyaw = relative.contains(Relative.Y_ROT) ? entity.getYRot() + yaw : yaw;
                    final float npitch = relative.contains(Relative.X_ROT)
                            ? entity.getXRot() + pitch : pitch;
                    rotateHanging(entity, nyaw);
                    entity.snapTo(nx, ny, nz, nyaw, npitch);
                    entity.setYHeadRot(nyaw);
                }
                switch (passengerMode) {
                    case 1 -> entity.ejectPassengers();
                    case 2 -> {
                        for (UUID passengerId : passengers) {
                            final Entity passenger = level.getEntity(passengerId);
                            if (passenger != null && passenger != entity && !passenger.isPassenger()) {
                                passenger.startRiding(entity, true, false);
                            }
                        }
                    }
                    case 3 -> {
                        for (UUID passengerId : passengers) {
                            final Entity passenger = level.getEntity(passengerId);
                            if (passenger != null && passenger.getVehicle() == entity) {
                                passenger.stopRiding();
                            }
                        }
                    }
                    default -> {
                    }
                }
            }
        } catch (RuntimeException error) {
            CrythstCreative.LOGGER.warn("Axiom manipulate_entity failed", error);
        }
    }

    private static void rotateHanging(Entity entity, float newYaw) {
        if (!(entity instanceof HangingEntity hanging)) {
            return;
        }
        final float changedYaw = newYaw - entity.getYRot();
        final int rotations = Math.round(changedYaw / 90.0F);
        hanging.rotate(ROTATIONS[rotations & 3]);
        if (entity instanceof ItemFrame frame && frame.getDirection().getAxis() == Direction.Axis.Y) {
            frame.setRotation(frame.getRotation() - Math.round(changedYaw / 45.0F));
        }
    }

    private static void mergeInto(CompoundTag left, CompoundTag right) {
        if (right.contains("axiom:modify")) {
            right.remove("axiom:modify");
            left.merge(right);
            return;
        }
        for (String key : new HashSet<>(right.keySet())) {
            final CompoundTag child = right.getCompoundOrEmpty(key);
            if (!child.isEmpty() && left.contains(key)) {
                final CompoundTag existing = left.getCompoundOrEmpty(key);
                mergeInto(existing, child);
                left.put(key, existing);
            } else {
                left.put(key, right.get(key).copy());
            }
        }
    }
}
