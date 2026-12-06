package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.CrythstEvents;
import io.mikaple.crythst.api.event.PhysicsTickEvent;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.math.Aabb;
import io.mikaple.crythst.math.Transform3d;
import io.mikaple.crythst.physics.body.BodyHandle;
import io.mikaple.crythst.physics.body.BodyType;
import io.mikaple.crythst.physics.structure.PhysicsStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Keeps Crythst physics bodies inside the plot they were created in.
 *
 * <p>Crythst exposes a post-step event and the level's {@code PhysicsWorld}, so
 * no extra Crythst API is required: after every fixed substep each dynamic body
 * is matched to a plot (first-seen position) and its AABB is clamped to that
 * plot's XZ bounds. Outward velocity is zeroed so the body cannot keep pushing
 * through the boundary. Loose boxes and structure bodies use the same path.</p>
 *
 * <p>Bodies created outside any claimed plot stay unconstrained; a body that
 * later rolls into a plot is adopted by that plot and cannot leave it.</p>
 */
public final class PlotPhysicsBounds {
    private static final double EPSILON = 1.0e-6;
    private static final Map<ServerLevel, Map<Long, Long>> BODY_PLOTS = new HashMap<>();
    private static AutoCloseable registration;

    private PlotPhysicsBounds() {
    }

    /** Registers the single global physics listener. */
    public static void register() {
        if (registration != null) {
            return;
        }
        registration = CrythstEvents.registerPostPhysicsTick(PlotPhysicsBounds::afterStep);
    }

    public static void clear() {
        BODY_PLOTS.clear();
    }

    private static void afterStep(PhysicsTickEvent event) {
        if (!CreativeConfigs.get().plotPhysicsBounds) {
            return;
        }
        final ServerLevel level = event.level();
        final PlotManager manager = PlotManager.get(level);
        if (manager.store().size() == 0) {
            BODY_PLOTS.remove(level);
            return;
        }
        final Map<Long, Long> owners = BODY_PLOTS.computeIfAbsent(level,
                ignored -> new HashMap<>());
        final Set<Long> live = new HashSet<>();
        for (BodyHandle body : event.physics().physicsWorld().bodies()) {
            if (!body.inWorld() || body.type() != BodyType.DYNAMIC) {
                continue;
            }
            live.add(body.id());
            Plot plot = ownedPlot(manager, owners, body);
            if (plot == null) {
                continue;
            }
            constrain(body, plot);
        }
        owners.keySet().retainAll(live);
    }

    private static Plot ownedPlot(PlotManager manager, Map<Long, Long> owners,
                                  BodyHandle body) {
        final Long plotId = owners.get(body.id());
        if (plotId != null) {
            final Plot plot = manager.store().byId(plotId).orElse(null);
            if (plot != null) {
                return plot;
            }
            owners.remove(body.id());
        }
        final Vector3d position = body.transform().position();
        final Plot plot = manager.at(BlockPos.containing(
                        position.x, position.y, position.z))
                .orElse(null);
        if (plot != null) {
            owners.put(body.id(), plot.id());
        }
        return plot;
    }

    private static void constrain(BodyHandle body, Plot plot) {
        final Vector3d correction = horizontalCorrection(body.aabb(), plot.bounds());
        if (correction == null) {
            return;
        }
        if (body.userData() instanceof PhysicsStructure structure && !structure.closed()) {
            // Structure teleport also updates the render pose/timeline.
            final Transform3d pose = structure.pose();
            structure.teleport(pose.withPosition(
                    new Vector3d(pose.position()).add(correction)));
        } else {
            final Transform3d transform = body.transform();
            body.teleport(transform.withPosition(
                    new Vector3d(transform.position()).add(correction)));
        }

        final Vector3d velocity = body.linearVelocity();
        double vx = velocity.x;
        double vz = velocity.z;
        if (correction.x > EPSILON && vx < 0.0) {
            vx = 0.0;
        } else if (correction.x < -EPSILON && vx > 0.0) {
            vx = 0.0;
        }
        if (correction.z > EPSILON && vz < 0.0) {
            vz = 0.0;
        } else if (correction.z < -EPSILON && vz > 0.0) {
            vz = 0.0;
        }
        if (vx != velocity.x || vz != velocity.z) {
            body.setLinearVelocity(new Vector3d(vx, velocity.y, vz));
        }
    }

    /**
     * Horizontal correction that moves the box back inside the plot, or
     * {@code null} when it already fits.
     */
    static Vector3d horizontalCorrection(Aabb box, RegionBounds bounds) {
        final Vector3d min = box.min();
        final Vector3d max = box.max();
        final double plotMinX = bounds.west();
        final double plotMaxX = bounds.east() + 1.0;
        final double plotMinZ = bounds.north();
        final double plotMaxZ = bounds.south() + 1.0;
        if (max.x - min.x > plotMaxX - plotMinX
                || max.z - min.z > plotMaxZ - plotMinZ) {
            // The body is wider than the plot; clamping would oscillate.
            return null;
        }
        double dx = 0.0;
        double dz = 0.0;
        if (min.x < plotMinX) {
            dx = plotMinX - min.x;
        } else if (max.x > plotMaxX) {
            dx = plotMaxX - max.x;
        }
        if (min.z < plotMinZ) {
            dz = plotMinZ - min.z;
        } else if (max.z > plotMaxZ) {
            dz = plotMaxZ - max.z;
        }
        if (Math.abs(dx) < EPSILON && Math.abs(dz) < EPSILON) {
            return null;
        }
        return new Vector3d(dx, 0.0, dz);
    }
}
