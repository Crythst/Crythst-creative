package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the PlotSquared {@code entity.cap.*} flags when entities spawn. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelEntityCapMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$applyPlotEntityCaps(Entity entity,
                                                     CallbackInfoReturnable<Boolean> callback) {
        if (PlotFlagRules.exceedsEntityCap((ServerLevel) (Object) this, entity)) {
            callback.setReturnValue(false);
        }
    }
}
