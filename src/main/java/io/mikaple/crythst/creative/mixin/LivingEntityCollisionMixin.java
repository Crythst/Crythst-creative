package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.essential.PlayerEntityCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes a collision-disabled player excluded from entity pushing. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityCollisionMixin {
    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$disablePushable(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof Player player
                && !PlayerEntityCollision.enabled((Entity) player)) {
            callback.setReturnValue(false);
        }
    }
}
