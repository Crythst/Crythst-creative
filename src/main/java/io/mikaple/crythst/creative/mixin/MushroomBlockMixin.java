package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWriteGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Confines huge mushrooms to the origin plot. */
@Mixin(MushroomBlock.class)
public abstract class MushroomBlockMixin {
    @Inject(method = "growMushroom", at = @At("HEAD"))
    private void crythstCreative$beginMushroom(ServerLevel level, BlockPos pos,
                                               BlockState state, RandomSource random,
                                               CallbackInfoReturnable<Boolean> callback) {
        PlotWriteGuard.begin(level, pos);
    }

    @Inject(method = "growMushroom", at = @At("RETURN"))
    private void crythstCreative$endMushroom(ServerLevel level, BlockPos pos,
                                             BlockState state, RandomSource random,
                                             CallbackInfoReturnable<Boolean> callback) {
        PlotWriteGuard.end();
    }
}
