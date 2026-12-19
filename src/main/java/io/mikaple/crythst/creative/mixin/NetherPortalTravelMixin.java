package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies {@code movement.portal.travel.deny}. */
@Mixin(NetherPortalBlock.class)
public abstract class NetherPortalTravelMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$denyPlotPortalTravel(ServerLevel level, Entity entity,
                                                      BlockPos pos,
                                                      CallbackInfoReturnable<TeleportTransition> callback) {
        // Portals are decorative in the plot world: they can be built and lit,
        // but never move entities out of the plot world.
        if (PlotWorld.isPlotWorld(level)) {
            callback.setReturnValue(null);
            return;
        }
        if (entity instanceof ServerPlayer player
                && !PlotPermissions.canBypass(player)
                && PlotFlagRules.disabled(level, pos, "movement.portal.travel.deny")) {
            callback.setReturnValue(null);
        }
    }
}
