package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.axiom.AxiomNoClip;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keeps vanilla's per-tick noPhysics flag in sync with Axiom no-clip. */
@Mixin(Player.class)
public abstract class PlayerNoClipMixin {
    @Redirect(method = "tick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z",
                    ordinal = 0))
    private boolean crythstCreative$syncAxiomNoClip(Player player) {
        if (player instanceof ServerPlayer serverPlayer && AxiomNoClip.enabled(serverPlayer)) {
            return true;
        }
        return player.isSpectator();
    }
}
