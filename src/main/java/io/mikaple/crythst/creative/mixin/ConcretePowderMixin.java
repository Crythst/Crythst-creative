package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies {@code world.concrete.harden.allow} when powder touches water. */
@Mixin(ConcretePowderBlock.class)
public abstract class ConcretePowderMixin {
    @Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$guardHardening(BlockState state, LevelReader level,
                                                ScheduledTickAccess ticks, BlockPos pos,
                                                Direction direction, BlockPos neighborPos,
                                                BlockState neighborState, RandomSource random,
                                                CallbackInfoReturnable<BlockState> callback) {
        if (PlotFlagRules.disabled(level instanceof net.minecraft.world.level.Level l
                ? l : null, pos, "world.concrete.harden.allow")) {
            callback.setReturnValue(state);
        }
    }
}
