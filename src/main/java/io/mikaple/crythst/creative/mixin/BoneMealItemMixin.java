package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWriteGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Confines bonemeal-driven features (trees, mushrooms, flowers) to one plot. */
@Mixin(BoneMealItem.class)
public abstract class BoneMealItemMixin {
    @Inject(method = "growCrop", at = @At("HEAD"))
    private static void crythstCreative$beginBonemeal(ItemStack stack, Level level,
                                                      BlockPos pos,
                                                      CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof ServerLevel server) {
            PlotWriteGuard.begin(server, pos);
        }
    }

    @Inject(method = "growCrop", at = @At("RETURN"))
    private static void crythstCreative$endBonemeal(ItemStack stack, Level level,
                                                    BlockPos pos,
                                                    CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof ServerLevel) {
            PlotWriteGuard.end();
        }
    }

    @Inject(method = "growWaterPlant", at = @At("HEAD"))
    private static void crythstCreative$beginWaterBonemeal(ItemStack stack, Level level,
                                                           BlockPos pos, Direction direction,
                                                           CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof ServerLevel server) {
            PlotWriteGuard.begin(server, pos);
        }
    }

    @Inject(method = "growWaterPlant", at = @At("RETURN"))
    private static void crythstCreative$endWaterBonemeal(ItemStack stack, Level level,
                                                         BlockPos pos, Direction direction,
                                                         CallbackInfoReturnable<Boolean> callback) {
        if (level instanceof ServerLevel) {
            PlotWriteGuard.end();
        }
    }
}
