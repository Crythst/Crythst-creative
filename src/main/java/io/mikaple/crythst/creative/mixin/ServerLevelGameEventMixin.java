package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.axiom.protocol.AxiomActions;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Axiom {@code set_no_physical_trigger}: suppress player-sourced game events. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelGameEventMixin {
    @Inject(method = "gameEvent", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$suppressPhysicalTrigger(Holder<GameEvent> event, Vec3 position,
                                                         GameEvent.Context context,
                                                         CallbackInfo callback) {
        if (context.sourceEntity() instanceof Player player
                && AxiomActions.noPhysicalTrigger(player.getUUID())) {
            callback.cancel();
        }
    }
}
