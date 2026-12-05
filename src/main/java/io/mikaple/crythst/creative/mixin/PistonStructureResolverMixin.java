package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents pistons from moving blocks across a plot boundary.
 *
 * <p>This mirrors PlotSquared's {@code BlockPistonExtendEvent} and
 * {@code BlockPistonRetractEvent}: the piston, every moved block and every
 * destination must belong to the same plot; otherwise the move is cancelled.</p>
 */
@Mixin(PistonStructureResolver.class)
public abstract class PistonStructureResolverMixin {
    @Shadow
    @Final
    private Level level;

    @Shadow
    @Final
    private BlockPos pistonPos;

    @Shadow
    @Final
    private Direction pushDirection;

    @Shadow
    @Final
    private boolean extending;

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private void crythstCreative$keepPistonInsidePlot(CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValueZ() || !(level instanceof ServerLevel server)
                || !PlotWorld.isPlotWorld(server)) {
            return;
        }
        final PlotManager manager = PlotManager.get(server);
        final Plot origin = manager.at(pistonPos).orElse(null);
        if (origin == null) {
            callback.setReturnValue(false);
            return;
        }
        if (extending && !samePlot(manager, pistonPos.relative(pushDirection), origin)) {
            callback.setReturnValue(false);
            return;
        }
        for (BlockPos pos : ((PistonStructureResolver) (Object) this).getToPush()) {
            if (!samePlot(manager, pos, origin)
                    || !samePlot(manager, pos.relative(pushDirection), origin)) {
                callback.setReturnValue(false);
                return;
            }
        }
        for (BlockPos pos : ((PistonStructureResolver) (Object) this).getToDestroy()) {
            if (!samePlot(manager, pos, origin)) {
                callback.setReturnValue(false);
                return;
            }
        }
    }

    private static boolean samePlot(PlotManager manager, BlockPos pos, Plot plot) {
        final Plot target = manager.at(pos).orElse(null);
        return target != null && target.id() == plot.id();
    }
}
