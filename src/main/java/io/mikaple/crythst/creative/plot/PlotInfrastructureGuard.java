package io.mikaple.crythst.creative.plot;

import java.util.function.Supplier;

/**
 * Thread-local escape hatch for writes to plot walls and roads.
 *
 * <p>The plot world's road and boundary blocks are protected against mobs,
 * explosions and unauthorised players. Command edits, claim wall updates and
 * admin tools must still be able to change them, so those write paths run
 * inside {@link #bypass(Supplier)}.</p>
 */
public final class PlotInfrastructureGuard {
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private PlotInfrastructureGuard() {
    }

    public static boolean isBypassed() {
        return DEPTH.get() > 0;
    }

    public static void begin() {
        DEPTH.set(DEPTH.get() + 1);
    }

    public static void end() {
        final int remaining = DEPTH.get() - 1;
        if (remaining <= 0) {
            DEPTH.remove();
        } else {
            DEPTH.set(remaining);
        }
    }

    public static <T> T bypass(Supplier<T> action) {
        begin();
        try {
            return action.get();
        } finally {
            end();
        }
    }

    public static void bypass(Runnable action) {
        bypass(() -> {
            action.run();
            return null;
        });
    }
}
