package io.mikaple.crythst.creative.core.world;

import com.mojang.serialization.Lifecycle;
import io.mikaple.crythst.creative.core.config.CreativeConfigs;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldGenSettings;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Server-side default overworld generation: a superflat world with three
 * layers of white concrete and one top layer of white stained glass, with
 * vanilla structure generation disabled.
 *
 * <p>Only the dedicated server changes its generator; the client keeps normal
 * world generation and does not need any worldgen registry or data changes.
 * The vanilla flat chunk generator is used, so clients can join a vanilla
 * server normally.</p>
 */
public final class OverworldFlatGenerator {
    public static final int CONCRETE_LAYERS = 3;
    public static final int GLASS_LAYERS = 1;

    private OverworldFlatGenerator() {
    }

    /** True only on the dedicated server and when enabled in config. */
    public static boolean enabled() {
        try {
            if (FabricLoader.getInstance().getEnvironmentType() != EnvType.SERVER) {
                return false;
            }
        } catch (Throwable ignored) {
            return false;
        }
        return CreativeConfigs.get().defaultOverworldSuperflat;
    }

    /** Layers from bottom to top, exposed for tests and diagnostics. */
    public static List<FlatLayerInfo> defaultLayers() {
        return List.of(
                new FlatLayerInfo(CONCRETE_LAYERS, Blocks.CONCRETE.white()),
                new FlatLayerInfo(GLASS_LAYERS, Blocks.STAINED_GLASS.white()));
    }

    public static ChunkGenerator createGenerator(HolderLookup.Provider registries) {
        final HolderGetter<Biome> biomes = registries.lookupOrThrow(Registries.BIOME);
        final Holder<Biome> plains = biomes.getOrThrow(Biomes.PLAINS);
        // An empty Optional would make vanilla use every registered structure
        // set; an explicit empty holder set disables structure generation.
        final FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(
                Optional.of(HolderSet.<StructureSet>empty()), plains, List.of());
        settings.getLayersInfo().addAll(defaultLayers());
        settings.updateLayers();
        return new FlatLevelSource(settings);
    }

    /**
     * Returns a copy of the world settings with only the overworld generator
     * replaced. Other dimensions (including the plot datapack dimension) are
     * preserved when the dimensions registry is rebuilt.
     */
    public static WorldGenSettings replace(WorldGenSettings settings,
                                           HolderLookup.Provider registries) {
        final WorldDimensions dimensions = settings.dimensions()
                .replaceOverworldGenerator(registries, createGenerator(registries));
        return new WorldGenSettings(settings.options(), dimensions);
    }

    /**
     * Builds a complete dimensions registry that keeps all existing datapack
     * dimensions while replacing the overworld with the flat generator.
     */
    public static WorldDimensions.Complete complete(WorldGenSettings settings,
                                                    HolderLookup.Provider registries,
                                                    Registry<LevelStem> existingDimensions) {
        final WorldDimensions replaced = replace(settings, registries).dimensions();
        final MappedRegistry<LevelStem> others = new MappedRegistry<>(
                Registries.LEVEL_STEM, Lifecycle.stable());
        for (Map.Entry<ResourceKey<LevelStem>, LevelStem> entry : existingDimensions.entrySet()) {
            if (LevelStem.OVERWORLD.equals(entry.getKey())) {
                continue;
            }
            final RegistrationInfo info = existingDimensions.registrationInfo(entry.getKey())
                    .orElse(RegistrationInfo.BUILT_IN);
            others.register(entry.getKey(), entry.getValue(), info);
        }
        return replaced.bake(others.freeze());
    }
}
