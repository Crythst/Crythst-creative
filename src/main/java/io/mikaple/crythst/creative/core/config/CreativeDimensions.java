package io.mikaple.crythst.creative.core.config;

import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Dimension allowlist for all creative tools.
 *
 * <p>Default: overworld and the dedicated plot dimension. The Nether and End
 * are disabled until the server owner opts in via
 * {@code config/crythst/creative.json}.</p>
 */
public final class CreativeDimensions {
    private CreativeDimensions() {
    }

    public static boolean isEnabled(Level level) {
        return level != null && isEnabled(level.dimension());
    }

    public static boolean isEnabled(ResourceKey<Level> dimension) {
        return dimension != null && enabled().contains(dimension.identifier().toString());
    }

    public static Set<String> enabled() {
        return Set.copyOf(new LinkedHashSet<>(CreativeConfigs.get().enabledDimensions));
    }

    public static boolean add(String dimensionId) {
        final String normalized = normalize(dimensionId);
        if (normalized == null) {
            return false;
        }
        final CreativeConfig config = CreativeConfigs.get().copy();
        if (config.enabledDimensions.stream().anyMatch(value -> value.equals(normalized))) {
            return false;
        }
        config.enabledDimensions.add(normalized);
        CreativeConfigs.update(config);
        return true;
    }

    public static boolean remove(String dimensionId) {
        final String normalized = normalize(dimensionId);
        if (normalized == null) {
            return false;
        }
        final CreativeConfig config = CreativeConfigs.get().copy();
        if (config.enabledDimensions.size() <= 1
                || !config.enabledDimensions.remove(normalized)) {
            return false;
        }
        CreativeConfigs.update(config);
        return true;
    }

    public static void reload() {
        CreativeConfigs.reload();
    }

    public static Path configPath() {
        return CreativeConfigs.path();
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final String trimmed = value.trim().toLowerCase(Locale.ROOT);
        final Identifier id = Identifier.tryParse(trimmed);
        return id == null ? null : id.toString();
    }
}
