package io.mikaple.crythst.creative.plot;

import io.mikaple.crythst.api.CrythstEvents;
import io.mikaple.crythst.api.event.PhysicsTickEvent;
import io.mikaple.crythst.api.physics.boundary.RegionBoundaries;
import io.mikaple.crythst.api.physics.boundary.RegionBoundary;
import io.mikaple.crythst.api.physics.boundary.RegionBoundaryDef;
import io.mikaple.crythst.api.world.RegionBounds;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import io.mikaple.crythst.physics.body.BodyHandle;
import io.mikaple.crythst.physics.body.BodyType;
import io.mikaple.crythst.physics.world.PhysicsWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Keeps Crythst physics bodies inside the plot they belong to using Crythst's
 * native swept region-boundary constraints.
 *
 * <p>Each plot that owns at least one body gets one {@link RegionBoundary}
 * whose {@code BodyFilter} matches the body ids currently assigned to that
 * plot. Assignment happens once, from the body's position, and survives until
 * the body is removed or the plot is deleted. The boundary sweeps the body's
 * previous AABB against the plot planes, so fast bodies stop at the first
 * boundary instead of being clamped on the far side.</p>
 *
 * <p>Bodies created outside any claimed plot stay unconstrained; a body that
 * later enters a plot is adopted by it and cannot leave. Plot bounds are
 * XZ-only columns, so vertical motion is untouched.</p>
 */
public final class PlotPhysicsBounds {
    private static final Map<ServerLevel, LevelState> LEVELS = new HashMap<>();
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
            final LevelState removed = LEVELS.remove(level);
            if (removed != null) {
                removed.removeBoundaries();
            }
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

        final Set<Long> live = new HashSet<>();
        for (BodyHandle body : world.bodies()) {
            if (!body.inWorld() || body.type() != BodyType.DYNAMIC) {
                continue;
            }
            live.add(body.id());
            Plot plot = ownedPlot(manager, state, body);
            if (plot != null) {
                ensureBoundary(world, state, plot);
            }
        }
        state.owners.keySet().retainAll(live);
    }

    private static Plot ownedPlot(PlotManager manager, LevelState state, BodyHandle body) {
        final Long plotId = state.owners.get(body.id());
        if (plotId != null) {
            final Plot plot = manager.store().byId(plotId).orElse(null);
            if (plot != null) {
                return plot;
            }
            state.owners.remove(body.id());
        }
        final Vector3d position = body.transform().position();
        final Plot plot = manager.at(BlockPos.containing(
                        position.x, position.y, position.z))
                .orElse(null);
        if (plot != null) {
            state.owners.put(body.id(), plot.id());
        }
        return plot;
    }

    private static void ensureBoundary(PhysicsWorld world, LevelState state, Plot plot) {
        final long plotId = plot.id();
        if (state.boundaries.containsKey(plotId)) {
            return;
        }
        final RegionBoundary boundary = RegionBoundaries.add(world,
                RegionBoundaryDef.builder(plot.bounds())
                        .filter(body -> {
                            final Long owner = state.owners.get(body.id());
                            return owner != null && owner == plotId;
                        })
                        .includeKinematic(false)
                        .build());
        state.boundaries.put(plotId, new Boundary(boundary, plot.bounds()));
    }

    private record Boundary(RegionBoundary boundary, RegionBounds bounds) {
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
