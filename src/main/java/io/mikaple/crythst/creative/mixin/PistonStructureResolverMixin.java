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

import java.util.LinkedHashSet;
import java.util.Set;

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
            cancel(server, callback);
            return;
        }
        if (extending && !samePlot(manager, pistonPos.relative(pushDirection), origin)) {
            cancel(server, callback);
            return;
        }
        for (BlockPos pos : ((PistonStructureResolver) (Object) this).getToPush()) {
            if (!samePlot(manager, pos, origin)
                    || !samePlot(manager, pos.relative(pushDirection), origin)) {
                cancel(server, callback);
                return;
            }
        }
        for (BlockPos pos : ((PistonStructureResolver) (Object) this).getToDestroy()) {
            if (!samePlot(manager, pos, origin)) {
                cancel(server, callback);
                return;
            }
        }
    }

    /**
     * Vanilla retraction sends the piston block event before the resolver runs.
     * The client can therefore animate a pull even though the server cancels
     * it. Re-send the authoritative block states around the piston so the
     * client snaps back immediately.
     */
    private void cancel(ServerLevel level, CallbackInfoReturnable<Boolean> callback) {
        final PistonStructureResolver resolver = (PistonStructureResolver) (Object) this;
        final Set<BlockPos> positions = new LinkedHashSet<>();
        positions.add(pistonPos);
        for (int i = 1; i <= 3; i++) {
            positions.add(pistonPos.relative(pushDirection, i));
        }
        for (BlockPos pos : resolver.getToPush()) {
            positions.add(pos);
            positions.add(pos.relative(pushDirection));
        }
        positions.addAll(resolver.getToDestroy());
        for (BlockPos pos : positions) {
            if (level.isLoaded(pos)) {
                level.getChunkSource().blockChanged(pos);
            }
        }
        callback.setReturnValue(false);
    }

    private static boolean samePlot(PlotManager manager, BlockPos pos, Plot plot) {
        final Plot target = manager.at(pos).orElse(null);
        return target != null && target.id() == plot.id();
    }
}
