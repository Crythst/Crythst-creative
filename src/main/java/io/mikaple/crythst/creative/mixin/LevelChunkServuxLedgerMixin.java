package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.compat.LedgerCompat;
import io.mikaple.crythst.creative.servux.ServuxLedgerLogging;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records block writes made by Servux tasks through the optional Ledger API. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkServuxLedgerMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void crythstCreative$logServuxBlockChange(BlockPos pos, BlockState state,
                                                      int flags,
                                                      CallbackInfoReturnable<BlockState> callback) {
        if (!ServuxLedgerLogging.isActive()) {
            return;
        }
        final BlockState before = callback.getReturnValue();
        if (before == null || before.equals(state)) {
            return;
        }
        final Level level = ((LevelChunk) (Object) this).getLevel();
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        final ServuxLedgerLogging.Entry active = ServuxLedgerLogging.current();
        if (active == null) {
            return;
        }
        LedgerCompat.logBlockChange(server, active.player(), active.source(),
                pos.immutable(), before, state);
    }
}
