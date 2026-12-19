package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.CrythstCreative;
import io.mikaple.crythst.creative.core.world.OverworldFlatGenerator;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the server-side superflat overworld before levels are created.
 *
 * <p>Runs only on the dedicated server (guarded by
 * {@link OverworldFlatGenerator#enabled()}). The registries, saved
 * {@link WorldGenSettings} and the saved-data entry are all updated together so
 * new and existing worlds use the flat generator consistently on future
 * starts.</p>
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerWorldGenMixin {
    @Shadow
    @Final
    @Mutable
    private LayeredRegistryAccess<RegistryLayer> registries;

    @Shadow
    @Final
    @Mutable
    private WorldGenSettings worldGenSettings;

    @Shadow
    @Final
    private SavedDataStorage savedDataStorage;

    @Inject(method = "loadLevel", at = @At("HEAD"))
    private void crythstCreative$useFlatOverworld(CallbackInfo callback) {
        if (!OverworldFlatGenerator.enabled()) {
            return;
        }
        final RegistryAccess.Frozen lookup = registries.compositeAccess();
        final Registry<LevelStem> dimensions = lookup.lookupOrThrow(Registries.LEVEL_STEM);
        final WorldGenSettings replaced = OverworldFlatGenerator.replace(worldGenSettings, lookup);
        final WorldDimensions.Complete complete = OverworldFlatGenerator.complete(
                worldGenSettings, lookup, dimensions);
        worldGenSettings = replaced;
        registries = registries.replaceFrom(RegistryLayer.DIMENSIONS,
                complete.dimensionsRegistryAccess(),
                registries.getLayer(RegistryLayer.RELOADABLE));
        savedDataStorage.set(WorldGenSettings.TYPE, replaced);
        CrythstCreative.LOGGER.info(
                "Overworld default generation set to superflat (3x white_concrete, 1x white_stained_glass)");
    }
}
