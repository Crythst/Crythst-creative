package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotPrecipitationGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks vanilla snow/ice formation so plot flags can filter it. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelPrecipitationMixin {
    @Inject(method = "tickPrecipitation", at = @At("HEAD"))
    private void crythstCreative$beginPrecipitation(BlockPos pos, CallbackInfo callback) {
        PlotPrecipitationGuard.begin();
    }

    @Inject(method = "tickPrecipitation", at = @At("RETURN"))
    private void crythstCreative$endPrecipitation(BlockPos pos, CallbackInfo callback) {
        PlotPrecipitationGuard.end();
    }
}
