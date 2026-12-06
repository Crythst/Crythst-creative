package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code item.pickup.members-only}. */
@Mixin(ItemEntity.class)
public abstract class ItemPickupMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardItemPickup(Player player, CallbackInfo callback) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || PlotPermissions.canBypass(serverPlayer)) {
            return;
        }
        final ItemEntity item = (ItemEntity) (Object) this;
        final Plot plot = PlotFlagRules.at(serverPlayer.level(), item.blockPosition());
        if (plot != null && plot.booleanFlag("item.pickup.members-only")
                && !PlotFlagRules.member(plot, serverPlayer)) {
            callback.cancel();
        }
    }
}
