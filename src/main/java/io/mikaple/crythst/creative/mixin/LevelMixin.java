package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotInfrastructureGuard;
import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops non-command block removal on plot roads and boundary walls.
 *
 * <p>Mobs, explosions, fire and unauthorised players all funnel through
 * {@link Level#setBlock}. Command edits set a thread-local bypass so admins can
 * still modify plot infrastructure.</p>
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void crythstCreative$protectPlotInfrastructure(BlockPos pos, BlockState state,
                                                           int flags, int recursion,
                                                           CallbackInfoReturnable<Boolean> callback) {
        final Level level = (Level) (Object) this;
        if (level.isClientSide() || !state.isAir()
                || PlotInfrastructureGuard.isBypassed()
                || !PlotWorld.isInfrastructure(level, pos)) {
            return;
        }
        callback.setReturnValue(false);
    }
}
