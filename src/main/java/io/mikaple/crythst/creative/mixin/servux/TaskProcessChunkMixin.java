package io.mikaple.crythst.creative.mixin.servux;

import io.mikaple.crythst.creative.servux.ServuxLedgerLogging;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Attributes any remaining Servux chunk-based task writes to the requester. */
@Mixin(targets = "fi.dy.masa.servux.scheduler.tasks.TaskProcessChunkBase")
public abstract class TaskProcessChunkMixin {
    @Inject(method = "execute", at = @At("HEAD"))
    private void crythstCreative$enterChunkTask(ProfilerFiller profiler,
                                                CallbackInfoReturnable<Boolean> callback) {
        ServuxLedgerLogging.enterTask(this);
    }

    @Inject(method = "execute", at = @At("RETURN"))
    private void crythstCreative$exitChunkTask(ProfilerFiller profiler,
                                               CallbackInfoReturnable<Boolean> callback) {
        ServuxLedgerLogging.exitTask(this);
    }
}
