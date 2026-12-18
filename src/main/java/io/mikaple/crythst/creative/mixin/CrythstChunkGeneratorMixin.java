package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.plot.PlotWorld;

import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/**
 * PlotSquared plot worlds do not run vanilla biome decoration or structures.
 * Crythst's custom generator only writes terrain; the vanilla
 * {@link net.minecraft.world.level.chunk.ChunkGenerator} base still applies
 * biome features afterwards unless suppressed.
 */
@Mixin(ChunkGenerator.class)
public abstract class CrythstChunkGeneratorMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPlotFeatures(WorldGenLevel level, ChunkAccess chunk,
                                                  StructureManager structureManager,
                                                  CallbackInfo callback) {
        if (level.getLevel().dimension().equals(PlotWorld.DIMENSION)) {
            callback.cancel();
        }
    }

    @Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
    private void crythstCreative$skipPlotStructures(HolderGetter.Provider holderGetter,
                                                     ChunkGeneratorStructureState state,
                                                     StructureManager structureManager,
                                                     ChunkAccess chunk,
                                                     StructureTemplateManager templateManager,
                                                     ResourceKey<Level> dimension,
                                                     CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback) {
        if (PlotWorld.DIMENSION.equals(dimension)) {
            callback.setReturnValue(CompletableFuture.completedFuture(chunk));
        }
    }
}
