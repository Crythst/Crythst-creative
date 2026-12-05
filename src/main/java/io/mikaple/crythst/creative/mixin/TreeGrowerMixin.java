package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWriteGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Confines sapling/tree growth to the origin plot. */
@Mixin(TreeGrower.class)
public abstract class TreeGrowerMixin {
    @Inject(method = "growTree", at = @At("HEAD"))
    private void crythstCreative$beginTreeGrowth(ServerLevel level, ChunkGenerator generator,
                                                 BlockPos pos, BlockState state,
                                                 RandomSource random,
                                                 CallbackInfoReturnable<Boolean> callback) {
        PlotWriteGuard.begin(level, pos);
    }

    @Inject(method = "growTree", at = @At("RETURN"))
    private void crythstCreative$endTreeGrowth(ServerLevel level, ChunkGenerator generator,
                                               BlockPos pos, BlockState state,
                                               RandomSource random,
                                               CallbackInfoReturnable<Boolean> callback) {
        PlotWriteGuard.end();
    }
}
