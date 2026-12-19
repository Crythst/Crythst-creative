package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps End portals usable as decoration in the plot world without teleporting. */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalTravelMixin {
    @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$denyPlotEndPortalTravel(ServerLevel level, Entity entity,
                                                         BlockPos pos,
                                                         CallbackInfoReturnable<TeleportTransition> callback) {
        if (PlotWorld.isPlotWorld(level)) {
            callback.setReturnValue(null);
        }
    }
}
