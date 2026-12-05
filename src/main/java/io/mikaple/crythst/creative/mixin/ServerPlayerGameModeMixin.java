package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotInfrastructureGuard;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows operators to break plot walls and roads.
 *
 * <p>{@code LevelMixin} protects those blocks from ordinary block removal. A
 * player-initiated break must temporarily bypass that guard when the player has
 * the plot bypass permission.</p>
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void crythstCreative$beginOperatorBreak(BlockPos pos,
                                                    CallbackInfoReturnable<Boolean> callback) {
        if (PlotPermissions.canBypass(player)) {
            PlotInfrastructureGuard.begin();
        }
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void crythstCreative$endOperatorBreak(BlockPos pos,
                                                  CallbackInfoReturnable<Boolean> callback) {
        if (PlotPermissions.canBypass(player)) {
            PlotInfrastructureGuard.end();
        }
    }
}
