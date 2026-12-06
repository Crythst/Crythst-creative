package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code world.effect.weaving-cobweb.allow}. */
@Mixin(targets = "net.minecraft.world.effect.WeavingMobEffect")
public abstract class WeavingEffectMixin {
    @Inject(method = "onMobRemoved", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardWeavingCobwebs(ServerLevel level, LivingEntity entity,
                                                     int amplifier,
                                                     Entity.RemovalReason reason,
                                                     CallbackInfo callback) {
        if (PlotFlagRules.disabled(level, entity.blockPosition(),
                "world.effect.weaving-cobweb.allow")) {
            callback.cancel();
        }
    }
}
