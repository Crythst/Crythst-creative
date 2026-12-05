package io.mikaple.crythst.creative.mixin;

import io.mikaple.crythst.creative.core.config.CreativeDimensions;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.LevelStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Only create levels whose dimension id is in the creative dimension allowlist.
 *
 * <p>The default config contains {@code minecraft:overworld} and
 * {@code crythst_creative:plot}; the Nether and End are absent, so they are not
 * generated until the server owner adds them with
 * {@code /creative dimensions add ...} or edits
 * {@code config/crythst/creative.json}.</p>
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerLevelFilterMixin {
    @Redirect(method = "createLevels",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/core/Registry;entrySet()Ljava/util/Set;"))
    private Set<Map.Entry<ResourceKey<LevelStem>, LevelStem>> crythstCreative$filterLevels(
            Registry<LevelStem> registry) {
        final Set<Map.Entry<ResourceKey<LevelStem>, LevelStem>> filtered = new LinkedHashSet<>();
        for (Map.Entry<ResourceKey<LevelStem>, LevelStem> entry : registry.entrySet()) {
            final ResourceKey<LevelStem> stem = entry.getKey();
            final ResourceKey<net.minecraft.world.level.Level> dimension =
                    ResourceKey.create(Registries.DIMENSION, stem.identifier());
            if (CreativeDimensions.isEnabled(dimension)) {
                filtered.add(entry);
            }
        }
        return filtered;
    }
}
