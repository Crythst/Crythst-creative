package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.essential.PlayerEntityCollision;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops a collision-disabled player from pushing nearby entities. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerCollisionMixin {
    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPushEntities(CallbackInfo callback) {
        if (!PlayerEntityCollision.enabled((ServerPlayer) (Object) this)) {
            callback.cancel();
        }
    }
}
