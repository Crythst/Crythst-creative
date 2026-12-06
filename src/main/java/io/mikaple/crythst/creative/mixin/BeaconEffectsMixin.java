package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code world.beacon-effects.allow}. */
@Mixin(BeaconBlockEntity.class)
public abstract class BeaconEffectsMixin {
    @Inject(method = "applyEffects", at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$guardBeaconEffects(Level level, BlockPos pos,
                                                           int levels,
                                                           Holder<MobEffect> primary,
                                                           Holder<MobEffect> secondary,
                                                           CallbackInfo callback) {
        if (PlotFlagRules.disabled(level, pos, "world.beacon-effects.allow")) {
            callback.cancel();
        }
    }
}
