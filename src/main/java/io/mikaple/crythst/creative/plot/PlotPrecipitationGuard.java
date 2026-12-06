package io.mikaple.crythst.creative.plot;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marks the vanilla precipitation pass so {@link io.mikaple.crythst.creative.mixin.LevelMixin}
 * can tell snow/ice formation apart from a player placing the same blocks.
 */
public final class PlotPrecipitationGuard {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private PlotPrecipitationGuard() {
    }

    public static void begin() {
        ACTIVE.set(true);
    }

    public static void end() {
        ACTIVE.set(false);
    }

    /** Whether this precipitation write should be cancelled by a plot flag. */
    public static boolean blocks(Level level, BlockPos pos, BlockState state) {
        if (!ACTIVE.get()) {
            return false;
        }
        if (state.is(Blocks.SNOW)) {
            return PlotFlagRules.disabled(level, pos, "world.snow.form.allow");
        }
        if (state.is(Blocks.ICE)) {
            return PlotFlagRules.disabled(level, pos, "world.ice.form.allow");
        }
        return false;
    }
}
