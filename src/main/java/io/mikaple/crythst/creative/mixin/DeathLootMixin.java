package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.essential.EssentialStore;
import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code player.death.keep-inventory} to player deaths inside plots. */
@Mixin(LivingEntity.class)
public abstract class DeathLootMixin {
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$keepPlotInventory(ServerLevel level, DamageSource source,
                                                   CallbackInfo callback) {
        if (!((Object) this instanceof ServerPlayer player)) {
            return;
        }
        if (EssentialStore.keepInventory(player.getUUID().toString())) {
            callback.cancel();
            return;
        }
        if (PlotPermissions.canBypass(player)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(level, player.blockPosition());
        if (plot != null && plot.booleanFlag("player.death.keep-inventory")) {
            callback.cancel();
        }
    }
}
