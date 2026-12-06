package io.mikaple.crythst.creative.gsit;

import io.mikaple.crythst.creative.mixin.ArmorStandAccessor;
import io.mikaple.crythst.creative.mixin.LivingEntityAccessor;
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
 * GSit-style seats and spinning.
 *
 * <p>Sit/lay seats use an invisible marker armour stand, which has zero
 * dimensions and therefore places the passenger exactly at the seat position.
 * Sneaking dismounts. Spin rotates the player in place and works with or
 * without a seat.</p>
 */
public final class GSitRuntime {
    private static final Map<UUID, SeatSession> SEATS = new HashMap<>();
    private static final Map<UUID, Integer> SPIN = new HashMap<>();

    private GSitRuntime() {
    }

    public enum Mode {
        SIT(Pose.SITTING),
        LAY(Pose.SLEEPING);

        private final Pose pose;

        Mode(Pose pose) {
            this.pose = pose;
        }
    }

    private record SeatSession(ArmorStand seat, Mode mode) {
    }

    /** Creates a seat at the given position. */
    public static boolean seatAt(ServerPlayer player, Vec3 position, Mode mode) {
        stopSeat(player);
        stopSpin(player);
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
        player.setPose(mode.pose);
        SEATS.put(player.getUUID(), new SeatSession(seat, mode));
        return true;
    }

    /** Sits at the player's feet, or stands up when already sitting. */
    public static boolean toggleSit(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.SIT) {
            stopSeat(player);
            return false;
        }
        return seatAt(player, player.position(), Mode.SIT);
    }

    /** Lies at the player's feet, or stands up when already laying. */
    public static boolean toggleLay(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        if (session != null && session.mode == Mode.LAY) {
            stopSeat(player);
            return false;
        }
        return seatAt(player, player.position(), Mode.LAY);
    }

    public static boolean isSeated(ServerPlayer player) {
        final SeatSession session = SEATS.get(player.getUUID());
        return session != null && player.getVehicle() == session.seat;
    }

    public static void stopSeat(ServerPlayer player) {
        final SeatSession session = SEATS.remove(player.getUUID());
        if (session != null) {
            if (player.getVehicle() == session.seat) {
                player.stopRiding();
            }
            session.seat.discard();
            player.setPose(Pose.STANDING);
            player.setNoGravity(false);
        }
    }

    /** GSit's spin pose requires standing still on the ground. */
    public static boolean canSpin(ServerPlayer player) {
        return !player.isShiftKeyDown() && player.onGround()
                && player.getVehicle() == null && !player.isSleeping();
    }

    /** Toggles the spin-attack pose; returns {@code true} when now spinning. */
    public static boolean toggleSpin(ServerPlayer player) {
        if (SPIN.remove(player.getUUID()) != null) {
            setSpinPose(player, false);
            return false;
        }
        if (!canSpin(player)) {
            return false;
        }
        SPIN.put(player.getUUID(), 1);
        setSpinPose(player, true);
        return true;
    }

    public static boolean isSpinning(ServerPlayer player) {
        return SPIN.containsKey(player.getUUID());
    }

    public static void stopSpin(ServerPlayer player) {
        if (SPIN.remove(player.getUUID()) != null) {
            setSpinPose(player, false);
        }
    }

    private static void setSpinPose(ServerPlayer player, boolean spinning) {
        ((LivingEntityAccessor) player).crythstCreative$setLivingEntityFlag(4, spinning);
        player.setPose(spinning ? Pose.SPIN_ATTACK : Pose.STANDING);
    }

    public static void tick(Iterable<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            final SeatSession session = SEATS.get(player.getUUID());
            if (session != null) {
                if (player.isShiftKeyDown()
                        || player.getVehicle() != session.seat
                        || !session.seat.isAlive()
                        || session.seat.level() != player.level()) {
                    stopSeat(player);
                } else {
                    // Player#updatePlayerPose resets non-vanilla poses each
                    // tick, so lie/sit poses must be re-applied.
                    player.setPose(session.mode.pose);
                }
            }
            if (SPIN.containsKey(player.getUUID())) {
                if (player.isShiftKeyDown()) {
                    stopSpin(player);
                    continue;
                }
                setSpinPose(player, true);
            }
        }
    }

    public static void clear(UUID uuid) {
        SPIN.remove(uuid);
        final SeatSession session = SEATS.remove(uuid);
        if (session != null) {
            session.seat.discard();
        }
    }

    public static void clearAll() {
        for (SeatSession session : SEATS.values()) {
            session.seat.discard();
        }
        SEATS.clear();
        SPIN.clear();
    }
}
