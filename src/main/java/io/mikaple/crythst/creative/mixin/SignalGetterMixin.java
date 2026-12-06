package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.SignalGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes {@code world.redstone.allow} silence every signal emitted inside a
 * plot. Consumers (pistons, doors, lamps, wires, repeaters) therefore see no
 * power from disabled plots without touching each block class.
 */
@Mixin(SignalGetter.class)
public interface SignalGetterMixin {
    @Inject(method = "getSignal", at = @At("HEAD"), cancellable = true)
    default void crythstCreative$mutePlotSignal(BlockPos pos, Direction direction,
                                                CallbackInfoReturnable<Integer> callback) {
        if (this instanceof ServerLevel level
                && PlotFlagRules.disabled(level, pos, "world.redstone.allow")) {
            callback.setReturnValue(0);
        }
    }

    @Inject(method = "getDirectSignal", at = @At("HEAD"), cancellable = true)
    default void crythstCreative$mutePlotDirectSignal(BlockPos pos, Direction direction,
                                                      CallbackInfoReturnable<Integer> callback) {
        if (this instanceof ServerLevel level
                && PlotFlagRules.disabled(level, pos, "world.redstone.allow")) {
            callback.setReturnValue(0);
        }
    }
}
