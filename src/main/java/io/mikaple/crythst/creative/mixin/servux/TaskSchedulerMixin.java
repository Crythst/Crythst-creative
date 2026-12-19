package io.mikaple.crythst.creative.mixin.servux;

import io.mikaple.crythst.creative.servux.ServuxLedgerLogging;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the Servux task execution window used for optional Ledger logging. */
@Mixin(targets = "fi.dy.masa.servux.scheduler.TaskScheduler")
public abstract class TaskSchedulerMixin {
    @Inject(method = "runTasks", at = @At("HEAD"))
    private void crythstCreative$beginServuxTick(ProfilerFiller profiler, CallbackInfo callback) {
        ServuxLedgerLogging.beginTick();
    }

    @Inject(method = "runTasks", at = @At("RETURN"))
    private void crythstCreative$endServuxTick(ProfilerFiller profiler, CallbackInfo callback) {
        ServuxLedgerLogging.endTick();
    }
}
