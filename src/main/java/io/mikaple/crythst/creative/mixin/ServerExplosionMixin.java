package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotManager;
import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Mirrors PlotSquared's explosion handling.
 *
 * <p>An explosion in a plot may only destroy blocks in the same plot when the
 * {@code damage.explosion.block.allow} flag is enabled. Explosions on roads or
 * unclaimed plots, or with the flag disabled, destroy no blocks. Blocks in
 * neighbouring plots are removed from the explosion's block list.</p>
 */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"), cancellable = true)
    private void crythstCreative$filterExplosionBlocks(
            CallbackInfoReturnable<List<BlockPos>> callback) {
        final List<BlockPos> positions = callback.getReturnValue();
        if (positions == null || positions.isEmpty()) {
            return;
        }
        final ServerExplosion explosion = (ServerExplosion) (Object) this;
        final ServerLevel level = explosion.level();
        if (!PlotWorld.isPlotWorld(level)) {
            return;
        }
        final PlotManager manager = PlotManager.get(level);
        final Plot origin = manager.at(BlockPos.containing(explosion.center())).orElse(null);
        if (origin == null || !origin.booleanFlag("damage.explosion.block.allow")) {
            callback.setReturnValue(List.of());
            return;
        }
        callback.setReturnValue(positions.stream()
                .filter(pos -> {
                    final Plot target = manager.at(pos).orElse(null);
                    return target != null && target.id() == origin.id();
                })
                .toList());
    }
}
