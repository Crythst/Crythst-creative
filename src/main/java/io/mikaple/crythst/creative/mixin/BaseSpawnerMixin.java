package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Honours the {@code mobSpawnerSpawning} plot-world setting. */
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPlotSpawners(ServerLevel level, BlockPos pos,
                                                  CallbackInfo callback) {
        if (!PlotFlagRules.mobSpawnerSpawning(level)) {
            callback.cancel();
        }
    }
}
