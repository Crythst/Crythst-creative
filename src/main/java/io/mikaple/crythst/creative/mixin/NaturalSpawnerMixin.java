package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotFlagRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * PlotSquared-style plot worlds honour the {@code naturalMobSpawning}
 * setting (disabled by default).
 *
 * <p>This also covers the initial per-chunk animal spawn during world
 * generation. Mob spawners are handled by {@code BaseSpawner}, not this class,
 * so configured spawners keep working.</p>
 */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
    @Inject(method = "spawnForChunk", at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$skipPlotNaturalSpawns(
            ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState state,
            List<MobCategory> categories, CallbackInfo callback) {
        if (!PlotFlagRules.naturalMobSpawning(level)) {
            callback.cancel();
        }
    }

    @Inject(method = "spawnMobsForChunkGeneration", at = @At("HEAD"), cancellable = true)
    private static void crythstCreative$skipPlotGenerationSpawns(
            ServerLevelAccessor level, BlockPos pos, net.minecraft.world.level.ChunkPos chunkPos,
            RandomSource random, CallbackInfo callback) {
        if (!PlotFlagRules.naturalMobSpawning(level.getLevel())) {
            callback.cancel();
        }
    }
}
