package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Disables patrol/phantom/trader custom spawners in plot worlds. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSpawnMixin {
    @Inject(method = "tickCustomSpawners", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPlotCustomSpawners(boolean spawnMonsters,
                                                       CallbackInfo callback) {
        if (PlotWorld.isPlotWorld((ServerLevel) (Object) this)) {
            callback.cancel();
        }
    }
}
