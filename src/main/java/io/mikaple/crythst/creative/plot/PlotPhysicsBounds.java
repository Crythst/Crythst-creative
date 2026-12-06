package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.CrythstEvents;
import io.mikaple.crythst.api.event.PhysicsTickEvent;
import io.mikaple.crythst.api.physics.boundary.RegionBoundaries;
import io.mikaple.crythst.api.physics.boundary.RegionBoundary;
import io.mikaple.crythst.api.physics.boundary.RegionBoundaryDef;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.math.Aabb;
import io.mikaple.crythst.physics.body.BodyHandle;
import io.mikaple.crythst.physics.body.BodyType;
import io.mikaple.crythst.physics.world.PhysicsWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps Crythst physics bodies inside the plot they belong to using Crythst's
 * native swept region-boundary constraints.
 *
 * <p>Each plot that owns at least one body gets one {@link RegionBoundary}
 * with an explicit body-id index. Assignment happens once, from the body's
 * position/AABB, and survives until the body is removed or the plot is deleted.
 * The boundary sweeps the body's previous AABB against the plot planes, so fast
 * bodies stop at the first boundary instead of being clamped on the far side.</p>
 *
 * <p>Bodies created outside any claimed plot stay unconstrained; a body that
 * later enters a plot is adopted by it and cannot leave. Admission also checks
 * the body's swept AABB for one fixed step, so a very fast body cannot cross a
 * plot between two position samples without being adopted. Plot bounds are
 * XZ-only columns, so vertical motion is untouched.</p>
 */
public final class PlotPhysicsBounds {
    private static final Map<ServerLevel, LevelState> LEVELS = new IdentityHashMap<>();
    private static AutoCloseable registration;

    private PlotPhysicsBounds() {
    }

    /** Registers the single global physics listener. */
    public static void register() {
        if (registration != null) {
            return;
        }
        registration = CrythstEvents.registerPrePhysicsTick(PlotPhysicsBounds::beforeStep);
    }

    /**
     * Drops all cached state and boundaries for one unloaded level.
     */
    public static void evict(ServerLevel level) {
        if (level == null) {
            return;
        }
        final LevelState state = LEVELS.remove(level);
        if (state != null) {
            state.removeBoundaries();
        }
    }

    /** Removes every constraint and clears cached ownership. */
    public static void clear() {
        for (LevelState state : LEVELS.values()) {
            state.removeBoundaries();
        }
        LEVELS.clear();
    }

    private static void beforeStep(PhysicsTickEvent event) {
        if (!CreativeConfigs.get().plotPhysicsBounds) {
            clear();
            return;
        }
        final ServerLevel level = event.level();
        final PlotManager manager = PlotManager.get(level);
        if (manager.store().size() == 0) {
            evict(level);
            return;
        }
        final LevelState state = LEVELS.computeIfAbsent(level, ignored -> new LevelState());
        final PhysicsWorld world = event.physics().physicsWorld();

        // Drop boundaries whose plot was deleted or whose bounds changed.
        state.boundaries.entrySet().removeIf(entry -> {
            final Plot plot = manager.store().byId(entry.getKey()).orElse(null);
            if (plot != null && plot.bounds().equals(entry.getValue().bounds())) {
                return false;
            }
            entry.getValue().boundary().remove();
            return true;
        });

        // First pass: assign every live dynamic body. Boundaries are created
        // only after this pass, so the native filter sees the complete owner
        // map for the first fixed step.
        final Set<Long> live = new HashSet<>();
        final Set<Long> usedPlots = new HashSet<>();
        final Map<Long, List<BodyHandle>> plotBodies = new HashMap<>();
        for (BodyHandle body : world.bodies()) {
            if (!body.inWorld() || body.type() != BodyType.DYNAMIC) {
                continue;
            }
            live.add(body.id());
            final Plot plot = ownedPlot(manager, state, body, event.timeStepSeconds());
            if (plot != null) {
                usedPlots.add(plot.id());
                plotBodies.computeIfAbsent(plot.id(), ignored -> new ArrayList<>()).add(body);
            }
        }
        state.owners.keySet().retainAll(live);

        // A plot with no remaining body must not keep a boundary alive: stale
        // boundaries would make every later step scan a filter that can never
        // match a body.
        state.boundaries.entrySet().removeIf(entry -> {
            if (usedPlots.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().boundary().remove();
            return true;
        });

        // Second pass: create/update boundaries after all ownership is known.
        // Passing the complete body set uses RegionBoundaries' explicit body
        // index: each step then checks only the plot boundary for that body,
        // not every plot in the level.
        for (Map.Entry<Long, List<BodyHandle>> entry : plotBodies.entrySet()) {
            manager.store().byId(entry.getKey()).ifPresent(plot ->
                    ensureBoundary(world, state, plot, entry.getValue()));
        }
    }

    private static Plot ownedPlot(PlotManager manager, LevelState state, BodyHandle body,
                                  double timeStepSeconds) {
        final Long plotId = state.owners.get(body.id());
        if (plotId != null) {
            final Plot plot = manager.store().byId(plotId).orElse(null);
            if (plot != null) {
                return plot;
            }
            state.owners.remove(body.id());
        }
        final Vector3d position = body.transform().position();
        Plot plot = manager.at(BlockPos.containing(
                        position.x, position.y, position.z))
                .orElse(null);
        if (plot == null) {
            // Catch bodies straddling a plot edge, or crossing a plot entirely
            // within one fixed step. The swept AABB is conservative, so it can
            // only adopt earlier, never let a plot pass through.
            plot = manager.overlapping(sweptBounds(body, timeStepSeconds)).orElse(null);
        }
        if (plot != null) {
            state.owners.put(body.id(), plot.id());
        }
        return plot;
    }

    private static Aabb sweptBounds(BodyHandle body, double timeStepSeconds) {
        final Aabb bounds = body.obb().toAabb();
        if (!(timeStepSeconds > 0.0) || !Double.isFinite(timeStepSeconds)) {
            return bounds;
        }
        final Vector3d velocity = body.linearVelocity();
        if (velocity.lengthSquared() == 0.0) {
            return bounds;
        }
        return bounds.union(bounds.offset(new Vector3d(velocity).mul(timeStepSeconds)));
    }

    private static void ensureBoundary(PhysicsWorld world, LevelState state, Plot plot,
                                       List<BodyHandle> bodies) {
        final long plotId = plot.id();
        final Set<Long> desiredBodies = new LinkedHashSet<>();
        for (BodyHandle body : bodies) {
            desiredBodies.add(body.id());
        }
        final Boundary existing = state.boundaries.get(plotId);
        if (existing != null && existing.bounds().equals(plot.bounds())
                && existing.bodies().equals(desiredBodies)) {
            return;
        }
        if (existing != null) {
            existing.boundary().remove();
        }
        final RegionBoundary boundary = RegionBoundaries.add(world,
                RegionBoundaryDef.builder(plot.bounds())
                        .bodies(bodies)
                        .includeKinematic(false)
                        .build());
        state.boundaries.put(plotId, new Boundary(boundary, plot.bounds(), desiredBodies));
    }

    private record Boundary(RegionBoundary boundary, RegionBounds bounds, Set<Long> bodies) {
    }

    private static final class LevelState {
        private final Map<Long, Long> owners = new HashMap<>();
        private final Map<Long, Boundary> boundaries = new HashMap<>();

        private void removeBoundaries() {
            for (Boundary boundary : boundaries.values()) {
                boundary.boundary().remove();
            }
            boundaries.clear();
            owners.clear();
        }
    }
}
