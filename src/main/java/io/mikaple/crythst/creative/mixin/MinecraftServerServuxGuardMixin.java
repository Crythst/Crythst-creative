package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.servux.ServuxPlotGuard;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * Runs before Servux's end-of-tick task scheduler (same RETURN ordinal=1
 * injection point, lower mixin priority) so Servux Litematica paste/fill/delete
 * tasks are checked against plot permissions before their first write.
 */
@Mixin(value = MinecraftServer.class, priority = 500)
public abstract class MinecraftServerServuxGuardMixin {
    @Inject(method = "tickServer", at = @At(value = "RETURN", ordinal = 1), order = 500)
    private void crythstCreative$guardServuxTasks(BooleanSupplier haveTime,
                                                  CallbackInfo callback) {
        ServuxPlotGuard.guardTasks((MinecraftServer) (Object) this);
    }
}
