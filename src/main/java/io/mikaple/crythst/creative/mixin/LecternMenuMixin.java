package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.Plot;
import io.mikaple.crythst.creative.plot.PlotFlagRules;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies {@code interact.lectern.take-book.allow}. */
@Mixin(LecternMenu.class)
public abstract class LecternMenuMixin {
    @Shadow
    @Final
    private Container lectern;

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardBookTake(Player player, int button,
                                               CallbackInfoReturnable<Boolean> callback) {
        if (button != LecternMenu.BUTTON_TAKE_BOOK
                || !(player instanceof ServerPlayer serverPlayer)
                || PlotPermissions.canBypass(serverPlayer)
                || !(lectern instanceof LecternBlockEntity blockEntity)) {
            return;
        }
        final Plot plot = PlotFlagRules.at(serverPlayer.level(), blockEntity.getBlockPos());
        if (plot != null && !plot.booleanFlag("interact.lectern.take-book.allow")
                && !PlotFlagRules.member(plot, serverPlayer)) {
            callback.setReturnValue(false);
        }
    }
}
