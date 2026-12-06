package io.mikaple.crythst.creative.gsit;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import io.mikaple.crythst.creative.mixin.LivingEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * GSit-style fake-player render layer for lay and spin poses.
 *
 * <p>The real player is hidden and a packet-only {@link ServerPlayer} copy is
 * shown to nearby players with the sleeping or spin-attack pose. Beds are faked
 * at the bottom of the world (the same trick GSit uses) so the client renders
 * the sleeping orientation without changing real blocks.</p>
 */
final class GSitNpc {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Optional<BlockPos>>
            SLEEP_BLOCK_POS = EntityDataSerializers.OPTIONAL_BLOCK_POS.createAccessor(14);

    private final ServerPlayer owner;
    private final ServerPlayer npc;
    private final Pose pose;
    private final boolean lay;
    private final BlockPos bedPos;
    private final BlockState oldBedState;
    private final Direction bedDirection;
    private final Set<UUID> viewers = new HashSet<>();

    GSitNpc(ServerPlayer owner, Pose pose, double y) {
        this.owner = owner;
        this.pose = pose;
        this.lay = pose == Pose.SLEEPING;
        final ServerLevel level = owner.level();
        final GameProfile profile = new GameProfile(UUID.randomUUID(),
                owner.getGameProfile().name(), owner.getGameProfile().properties());
        this.npc = new ServerPlayer(level.getServer(), level, profile,
                owner.clientInformation());
        this.npc.connection = owner.connection;
        this.npc.setPos(owner.getX(), y, owner.getZ());
        this.npc.setYRot(owner.getYRot());
        this.npc.setYHeadRot(owner.getYRot());
        this.npc.setYBodyRot(owner.getYRot());
        this.npc.setPose(pose);
        if (pose == Pose.SPIN_ATTACK) {
            ((LivingEntityAccessor) npc).crythstCreative$setLivingEntityFlag(4, true);
        }
        this.bedDirection = direction(owner.getYRot());
        this.bedPos = new BlockPos(owner.blockPosition().getX(), level.getMinY(),
                owner.blockPosition().getZ());
        this.oldBedState = level.getBlockState(bedPos);
        if (lay) {
            this.npc.getEntityData().set(SLEEP_BLOCK_POS, Optional.of(bedPos));
        }
        owner.setInvisible(true);
    }

    void tick(ServerLevel level) {
        for (ServerPlayer viewer : level.getServer().getPlayerList().getPlayers()) {
            if (viewer.level() == level) {
                addViewer(viewer);
            }
        }
    }

    private void addViewer(ServerPlayer viewer) {
        if (viewer == owner || !viewers.add(viewer.getUUID())) {
            return;
        }
        final List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        packets.add(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LATENCY,
                        ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME),
                List.of(npc)));
        packets.add(new ClientboundAddEntityPacket(npc.getId(), npc.getUUID(),
                npc.getX(), npc.getY(), npc.getZ(), npc.getXRot(), npc.getYRot(),
                npc.getType(), 0, npc.getDeltaMovement(), npc.getYHeadRot()));
        packets.add(new ClientboundSetEntityDataPacket(npc.getId(),
                npc.getEntityData().getNonDefaultValues()));
        packets.add(npcEquipmentPacket());
        packets.add(hiddenOwnerEquipmentPacket());
        if (lay) {
            packets.add(new ClientboundBlockUpdatePacket(bedPos,
                    Blocks.BED.white().defaultBlockState()
                            .setValue(BedBlock.FACING, bedDirection.getOpposite())
                            .setValue(BedBlock.PART, BedPart.HEAD)));
        }
        for (Packet<? super ClientGamePacketListener> packet : packets) {
            viewer.connection.send(packet);
        }
    }

    void remove() {
        final List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
        packets.add(new ClientboundPlayerInfoRemovePacket(List.of(npc.getUUID())));
        packets.add(new ClientboundRemoveEntitiesPacket(npc.getId()));
        packets.add(new ClientboundSetEquipmentPacket(owner.getId(), ownerEquipmentList()));
        if (lay) {
            packets.add(new ClientboundBlockUpdatePacket(bedPos, oldBedState));
        }
        for (UUID viewerId : viewers) {
            final ServerPlayer viewer = owner.level().getServer().getPlayerList()
                    .getPlayer(viewerId);
            if (viewer == null) {
                continue;
            }
            for (Packet<? super ClientGamePacketListener> packet : packets) {
                viewer.connection.send(packet);
            }
        }
        viewers.clear();
        if (!owner.hasEffect(MobEffects.INVISIBILITY)) {
            owner.setInvisible(false);
        }
    }

    private ClientboundSetEquipmentPacket npcEquipmentPacket() {
        final List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment.add(Pair.of(slot, owner.getItemBySlot(slot)));
        }
        return new ClientboundSetEquipmentPacket(npc.getId(), equipment);
    }

    private ClientboundSetEquipmentPacket hiddenOwnerEquipmentPacket() {
        final List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment.add(Pair.of(slot, ItemStack.EMPTY));
        }
        return new ClientboundSetEquipmentPacket(owner.getId(), equipment);
    }

    private List<Pair<EquipmentSlot, ItemStack>> ownerEquipmentList() {
        final List<Pair<EquipmentSlot, ItemStack>> equipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment.add(Pair.of(slot, owner.getItemBySlot(slot)));
        }
        return equipment;
    }

    private static Direction direction(float yaw) {
        return (yaw >= 135.0F || yaw < -135.0F) ? Direction.NORTH
                : (yaw >= -135.0F && yaw < -45.0F) ? Direction.EAST
                : (yaw >= -45.0F && yaw < 45.0F) ? Direction.SOUTH : Direction.WEST;
    }
}
