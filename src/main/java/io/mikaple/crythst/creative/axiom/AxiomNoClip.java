package io.mikaple.crythst.creative.axiom;

import io.mikaple.crythst.creative.axiom.protocol.AxiomPermissions;
import net.minecraft.server.level.ServerPlayer;

/** Server-side eligibility check for Axiom's client-driven no-clip mode. */
public final class AxiomNoClip {
    private AxiomNoClip() {
    }

    public static boolean enabled(ServerPlayer player) {
        return player != null
                && AxiomModule.isActive(player)
                && AxiomPermissions.allowed(player, "axiom.capability.no_clip")
                && player.getAbilities().flying
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isSleeping()
                && !player.isSwimming();
    }
}
