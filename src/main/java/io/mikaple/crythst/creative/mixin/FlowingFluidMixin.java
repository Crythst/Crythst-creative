package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stops liquids crossing plot boundaries or spreading from roads.
 *
 * <p>PlotSquared cancels {@code BlockFromToEvent} when the source and target
 * belong to different plots, when the target is a road, or when an owned plot
 * would leak into an unowned/road area.</p>
 */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$keepLiquidInsidePlot(LevelAccessor level, BlockPos pos,
                                                      BlockState state, Direction direction,
                                                      FluidState fluidState,
                                                      CallbackInfo callback) {
        if (!(level instanceof ServerLevel server) || !PlotWorld.isPlotWorld(server)) {
            return;
        }
        final PlotManager manager = PlotManager.get(server);
        if (PlotWorld.isInfrastructure(server, pos)) {
            callback.cancel();
            return;
        }
        final Plot destination = manager.at(pos).orElse(null);
        Plot source = null;
        for (Direction side : Direction.values()) {
            final BlockPos neighbor = pos.relative(side);
            final FluidState neighborFluid = server.getFluidState(neighbor);
            if (neighborFluid.isEmpty()
                    || !neighborFluid.getType().isSame(fluidState.getType())) {
                continue;
            }
            if (PlotWorld.isInfrastructure(server, neighbor)) {
                callback.cancel();
                return;
            }
            final Plot from = manager.at(neighbor).orElse(null);
            if (from != null) {
                source = from;
                break;
            }
        }
        // Per-plot flow policy. "default" keeps the PlotSquared boundary rule,
        // "false" freezes liquids and "true" allows them to flow normally
        // inside their own plot.
        if (destination != null) {
            final String mode = destination.flagValue("world.liquid.flow.mode");
            if ("false".equals(mode)) {
                callback.cancel();
                return;
            }
            if ("true".equals(mode)) {
                return;
            }
        }
        if (source != null && "false".equals(source.flagValue("world.liquid.flow.mode"))) {
            callback.cancel();
            return;
        }
        if (destination != null) {
            if (source == null || source.id() != destination.id()) {
                callback.cancel();
            }
        } else if (source != null) {
            callback.cancel();
        }
    }
}
