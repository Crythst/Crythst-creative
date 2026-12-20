package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.essential.EssentialRuntime;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies {@code damage.player.receive.deny} inside claimed plots. */
@Mixin(ServerPlayer.class)
public abstract class PlayerDamageMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$denyPlotDamage(ServerLevel level, DamageSource source,
                                                float amount,
                                                CallbackInfoReturnable<Boolean> callback) {
        final ServerPlayer player = (ServerPlayer) (Object) this;
        if (EssentialRuntime.isSuiciding(player)) {
            return;
        }
        if (EssentialRuntime.isGod(player)) {
            callback.setReturnValue(false);
            return;
        }
        if (PlotPermissions.canBypass(player)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(level, player.blockPosition());
        if (plot != null && plot.booleanFlag("damage.player.receive.deny")) {
            callback.setReturnValue(false);
        }
    }
}
