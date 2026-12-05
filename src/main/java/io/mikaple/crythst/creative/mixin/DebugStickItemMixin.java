package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.permission.VanillaPermissions;
import io.mikaple.crythst.creative.plot.PlotProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DebugStickItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enables the debug stick for default players while respecting plot protection. */
@Mixin(DebugStickItem.class)
public abstract class DebugStickItemMixin {
    @Redirect(method = "handleInteraction",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;canUseGameMasterBlocks()Z"))
    private boolean crythstCreative$allowDefaultDebugStick(ServerPlayer player) {
        return player.canUseGameMasterBlocks() || VanillaPermissions.allows(player);
    }

    @Inject(method = "handleInteraction", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$protectPlotFromDebugStick(ServerPlayer player, BlockState state,
                                                            LevelAccessor level, BlockPos pos,
                                                            boolean update, ItemStack stack,
                                                            CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof Level world && !PlotProtection.canModifyBlock(player, world, pos)) {
            callback.setReturnValue(false);
        }
    }
}
