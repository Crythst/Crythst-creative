package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies {@code item.block.drop.allow} to block drops. */
@Mixin(Block.class)
public abstract class BlockDropMixin {
    @Inject(method = "popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$guardBlockDrop(Level level, BlockPos pos,
                                                       ItemStack stack, CallbackInfo callback) {
        if (PlotFlagRules.disabled(level, pos, "item.block.drop.allow")) {
            callback.cancel();
        }
    }

    @Inject(method = "popResourceFromFace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$guardFacedBlockDrop(Level level, BlockPos pos,
                                                            Direction direction, ItemStack stack,
                                                            CallbackInfo callback) {
        if (PlotFlagRules.disabled(level, pos, "item.block.drop.allow")) {
            callback.cancel();
        }
    }
}
