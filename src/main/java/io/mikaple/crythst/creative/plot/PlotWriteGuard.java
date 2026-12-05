package io.mikaple.crythst.creative.plot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Scopes player-triggered structure growth to its origin plot.
 *
 * <p>PlotSquared filters {@code StructureGrowEvent} block lists: a tree, huge
 * mushroom or bonemeal feature may only write into the plot it started in.
 * Vanilla features do not expose an equivalent event, so the growth entry
 * points push their origin plot here and {@code LevelMixin} drops any write
 * outside it.</p>
 */
public final class PlotWriteGuard {
    private record Scope(ServerLevel level, Plot origin) {
    }

    private static final ThreadLocal<ArrayDeque<Scope>> SCOPES =
            ThreadLocal.withInitial(ArrayDeque::new);

    private PlotWriteGuard() {
    }

    public static void begin(ServerLevel level, BlockPos originPos) {
        final Plot origin = PlotManager.get(level).at(originPos).orElse(null);
        SCOPES.get().push(new Scope(level, origin));
    }

    public static void begin(ServerLevel level, Plot origin) {
        SCOPES.get().push(new Scope(level, origin));
    }

    public static void end() {
        final ArrayDeque<Scope> scopes = SCOPES.get();
        if (!scopes.isEmpty()) {
            scopes.pop();
        }
        if (scopes.isEmpty()) {
            SCOPES.remove();
        }
    }

    public static boolean shouldBlock(Level level, BlockPos pos) {
        final ArrayDeque<Scope> scopes = SCOPES.get();
        final Scope scope = scopes.peek();
        if (scope == null || !(level instanceof ServerLevel server)
                || !PlotWorld.isPlotWorld(server)
                || !scope.level().dimension().equals(server.dimension())) {
            return false;
        }
        if (scope.origin() == null) {
            return true;
        }
        final Plot target = PlotManager.get(server).at(pos).orElse(null);
        return target == null || target.id() != scope.origin().id();
    }
}
