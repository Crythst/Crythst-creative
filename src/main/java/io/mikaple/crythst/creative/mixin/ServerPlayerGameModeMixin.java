package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.permission.NewPlayerCooldown;
import io.mikaple.crythst.creative.plot.PlotInfrastructureGuard;
import io.mikaple.crythst.creative.plot.PlotPermissions;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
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

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$beginOperatorBreak(BlockPos pos,
                                                    CallbackInfoReturnable<Boolean> callback) {
        if (NewPlayerCooldown.restricted(player)) {
            resyncBlock(pos);
            callback.setReturnValue(false);
            return;
        }
        if (PlotPermissions.canBypass(player)) {
            PlotInfrastructureGuard.begin();
        }
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void crythstCreative$endOperatorBreak(BlockPos pos,
                                                  CallbackInfoReturnable<Boolean> callback) {
        if (PlotPermissions.canBypass(player) && !NewPlayerCooldown.restricted(player)) {
            PlotInfrastructureGuard.end();
        }
    }

    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$beginOperatorItemUse(ServerPlayer player, Level level,
                                                      ItemStack stack, InteractionHand hand,
                                                      CallbackInfoReturnable<InteractionResult> callback) {
        if (NewPlayerCooldown.restricted(player)) {
            callback.setReturnValue(InteractionResult.FAIL);
            return;
        }
        if (PlotPermissions.canBypass(player)) {
            PlotInfrastructureGuard.begin();
        }
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void crythstCreative$endOperatorItemUse(ServerPlayer player, Level level,
                                                    ItemStack stack, InteractionHand hand,
                                                    CallbackInfoReturnable<InteractionResult> callback) {
        if (PlotPermissions.canBypass(player) && !NewPlayerCooldown.restricted(player)) {
            PlotInfrastructureGuard.end();
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$beginOperatorBlockUse(ServerPlayer player, Level level,
                                                       ItemStack stack, InteractionHand hand,
                                                       BlockHitResult hit,
                                                       CallbackInfoReturnable<InteractionResult> callback) {
        if (NewPlayerCooldown.restricted(player)) {
            resyncBlock(hit.getBlockPos());
            resyncBlock(hit.getBlockPos().relative(hit.getDirection()));
            callback.setReturnValue(InteractionResult.FAIL);
            return;
        }
        if (PlotPermissions.canBypass(player)) {
            PlotInfrastructureGuard.begin();
        }
    }

    private void resyncBlock(net.minecraft.core.BlockPos pos) {
        if (player != null && player.connection != null && pos != null) {
            player.connection.send(new ClientboundBlockUpdatePacket(player.level(), pos));
        }
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void crythstCreative$endOperatorBlockUse(ServerPlayer player, Level level,
                                                     ItemStack stack, InteractionHand hand,
                                                     BlockHitResult hit,
                                                     CallbackInfoReturnable<InteractionResult> callback) {
        if (PlotPermissions.canBypass(player) && !NewPlayerCooldown.restricted(player)) {
            PlotInfrastructureGuard.end();
        }
    }
}
