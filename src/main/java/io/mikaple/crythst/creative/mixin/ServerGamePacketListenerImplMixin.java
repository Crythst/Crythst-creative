package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.axiom.AxiomModule;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets Axiom's no-clip capability move through blocks.
 *
 * <p>Vanilla's server movement handler teleports a player back when the new
 * position collides with blocks, which makes client-side no-clip unusable.
 * AxiomPaper handles this through {@code PlayerFailMoveEvent}; Fabric has no
 * equivalent event, so the movement checks are skipped for an active Axiom
 * player who is flying, matching the Paper plugin's bypass condition.</p>
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "shouldCheckPlayerMovement", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$allowAxiomNoClipSpeed(boolean fallFlying,
                                                      CallbackInfoReturnable<Boolean> callback) {
        if (axiomNoClip(player)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "isEntityCollidingWithAnythingNew", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$allowAxiomNoClipCollision(LevelReader level, Entity entity,
                                                           AABB box, double x, double y,
                                                           double z,
                                                           CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof ServerPlayer serverPlayer && axiomNoClip(serverPlayer)) {
            callback.setReturnValue(false);
        }
    }

    private static boolean axiomNoClip(ServerPlayer player) {
        return player != null && player.getAbilities().flying && AxiomModule.isActive(player);
    }
}
