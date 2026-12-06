package io.mikaple.crythst.creative.gsit;

import io.mikaple.crythst.creative.mixin.ArmorStandAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * GSit-style seats.
 *
 * <p>Sit uses the real player on an invisible marker armour stand. Lay and spin
 * additionally hide the real player and render a packet-only fake player with
 * the sleeping or spin-attack pose, matching GSit's NPC layer.</p>
 */
public final class GSitRuntime {
    private static final Map<UUID, SeatSession> SEATS = new HashMap<>();

    private GSitRuntime() {
    }

    public enum Mode {
        SIT(Pose.SITTING, false),
        LAY(Pose.SLEEPING, true),
        SPIN(Pose.SPIN_ATTACK, true);

        private final Pose pose;
        private final boolean npc;

        Mode(Pose pose, boolean npc) {
            this.pose = pose;
            this.npc = npc;
        }
    }

    private record SeatSession(ArmorStand seat, Mode mode, GSitNpc npc) {
    }

    /** Creates a seat at the given position. */
    public static boolean seatAt(ServerPlayer player, Vec3 position, Mode mode) {
        if (mode == Mode.SPIN && !canSpin(player)) {
            return false;
        }
        stopSeat(player);
        final ServerLevel level = player.level();
        final ArmorStand seat = new ArmorStand(EntityTypes.ARMOR_STAND, level);
        ((ArmorStandAccessor) seat).crythstCreative$setMarker(true);
        seat.setInvisible(true);
        seat.setNoGravity(true);
        seat.setPermanentlyInvulnerable(true);
        seat.setSilent(true);
        seat.setNoBasePlate(true);
        final double y = position.y + (mode == Mode.LAY ? 0.1125 * player.getScale() : 0.0);
        seat.setPos(position.x, y, position.z);
        seat.setYRot(player.getYRot());
        if (!level.addFreshEntity(seat)) {
            seat.discard();
            return false;
        }
        if (!player.startRiding(seat, true, true)) {
            seat.discard();
            return false;
        }
        player.setNoGravity(true);
        final GSitNpc npc = mode.npc ? new GSitNpc(player, mode.pose, y) : null;
        SEATS.put(player.getUUID(), new SeatSession(seat, mode, npc));
        return true;
    }

    public static boolean toggleSit(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.SIT) {
            stopSeat(player);
            return false;
        }
        return seatAt(player, player.position(), Mode.SIT);
    }

    public static boolean toggleLay(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.LAY) {
            stopSeat(player);
            return false;
        }
        return seatAt(player, player.position(), Mode.LAY);
    }

    /** GSit's spin pose requires standing still on the ground. */
    public static boolean canSpin(ServerPlayer player) {
        return !player.isShiftKeyDown() && player.onGround()
                && player.getVehicle() == null && !player.isSleeping();
    }

    /** Toggles the spin pose; returns {@code true} when now spinning. */
    public static boolean toggleSpin(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.SPIN) {
            stopSeat(player);
            return false;
        }
        return seatAt(player, player.position(), Mode.SPIN);
    }

    public static boolean isSpinning(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        return session != null && session.mode == Mode.SPIN;
    }

    public static void stopSpin(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.SPIN) {
            stopSeat(player);
        }
    }

    public static void stopSeat(ServerPlayer player) {
        final SeatSession session = SEATS.remove(player.getUUID());
        if (session == null) {
            return;
        }
        if (session.npc != null) {
            session.npc.remove();
        }
        if (player.getVehicle() == session.seat) {
            player.stopRiding();
        }
        session.seat.discard();
        player.setPose(Pose.STANDING);
        player.setNoGravity(false);
    }

    public static void tick(Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            final SeatSession session = SEATS.get(player.getUUID());
            if (session == null) {
                continue;
            }
            if (player.isShiftKeyDown()
                    || player.getVehicle() != session.seat
                    || !session.seat.isAlive()
                    || session.seat.level() != player.level()) {
                stopSeat(player);
                continue;
            }
            // Match GSit's SeatEntity: keep the seat yaw following the rider.
            // Do not set the real player's pose; the client camera must stay
            // stable, and Player#updatePlayerPose would fight the pose anyway.
            session.seat.setYRot(player.getYRot());
            session.seat.setYHeadRot(player.getYRot());
            session.seat.yRotO = session.seat.getYRot();
            if (session.npc != null) {
                session.npc.tick(player.level());
            }
        }
    }

    public static void clear(UUID uuid) {
        final SeatSession session = SEATS.remove(uuid);
        if (session != null) {
            if (session.npc != null) {
                session.npc.remove();
            }
            session.seat.discard();
        }
    }

    public static void clearAll() {
        for (SeatSession session : SEATS.values()) {
            if (session.npc != null) {
                session.npc.remove();
            }
            session.seat.discard();
        }
        SEATS.clear();
    }
}
