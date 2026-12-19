package io.mikaple.crythst.creative.mixin.servux;

import io.mikaple.crythst.creative.servux.ServuxLedgerLogging;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Attributes Servux Litematica paste task writes to their requesting player. */
@Mixin(targets = "fi.dy.masa.servux.scheduler.tasks.TaskPasteSchematicPerChunkDirect")
public abstract class TaskPasteMixin {
    @Inject(method = "execute", at = @At("HEAD"))
    private void crythstCreative$enterPasteTask(ProfilerFiller profiler,
                                                CallbackInfoReturnable<Boolean> callback) {
        ServuxLedgerLogging.enterTask(this);
    }

    @Inject(method = "execute", at = @At("RETURN"))
    private void crythstCreative$exitPasteTask(ProfilerFiller profiler,
                                               CallbackInfoReturnable<Boolean> callback) {
        ServuxLedgerLogging.exitTask(this);
    }
}
