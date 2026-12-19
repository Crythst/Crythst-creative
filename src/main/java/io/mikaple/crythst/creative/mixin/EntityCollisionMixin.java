package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.essential.PlayerEntityCollision;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Disables entity pushing/collision for players that opted out. */
@Mixin(Entity.class)
public abstract class EntityCollisionMixin {
    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPush(Entity entity, CallbackInfo callback) {
        if (!PlayerEntityCollision.enabled((Entity) (Object) this, entity)) {
            callback.cancel();
        }
    }

    @Inject(method = "canCollideWith", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipCollision(Entity entity,
                                               CallbackInfoReturnable<Boolean> callback) {
        if (!PlayerEntityCollision.enabled((Entity) (Object) this, entity)) {
            callback.setReturnValue(false);
        }
    }
}
