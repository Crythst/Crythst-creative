package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code interact.sculk-sensor.allow} for non-member players. */
@Mixin(SculkSensorBlock.class)
public abstract class SculkSensorMixin {
    @Inject(method = "activate", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardSculkActivation(Entity entity, Level level, BlockPos pos,
                                                      BlockState state, int power,
                                                      int frequency, CallbackInfo callback) {
        if (blocked(entity, level, pos)) {
            callback.cancel();
        }
    }

    @Inject(method = "tryResonateVibration", at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$guardSculkResonance(Entity entity, Level level,
                                                            BlockPos pos, int frequency,
                                                            CallbackInfo callback) {
        if (blocked(entity, level, pos)) {
            callback.cancel();
        }
    }

    private static boolean blocked(Entity entity, Level level, BlockPos pos) {
        if (!(entity instanceof ServerPlayer player)
                || PlotPermissions.canBypass(player)) {
            return false;
        }
        final Plot plot = PlotFlagRules.at(level, pos);
        return plot != null && !plot.booleanFlag("interact.sculk-sensor.allow")
                && !PlotFlagRules.member(plot, player);
    }
}
