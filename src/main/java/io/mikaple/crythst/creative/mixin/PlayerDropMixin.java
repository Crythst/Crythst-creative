package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies {@code item.player.drop.allow}. */
@Mixin(ServerPlayer.class)
public abstract class PlayerDropMixin {
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardPlayerDrop(ItemStack stack, boolean dropAround,
                                                 Prediction prediction,
                                                 CallbackInfoReturnable<ItemEntity> callback) {
        final ServerPlayer player = (ServerPlayer) (Object) this;
        if (PlotPermissions.canBypass(player)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(player.level(), player.blockPosition());
        if (plot != null && !plot.booleanFlag("item.player.drop.allow")) {
            callback.setReturnValue(null);
        }
    }
}
