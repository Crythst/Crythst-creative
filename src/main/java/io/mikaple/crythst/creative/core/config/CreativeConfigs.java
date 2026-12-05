package io.mikaple.crythst.creative.core.config;

import io.mikaple.crythst.api.config.ConfigFile;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Lazy singleton over Crythst's {@link ConfigFile} for {@link CreativeConfig}. */
public final class CreativeConfigs {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("crythst").resolve("creative.json");
    private static final ConfigFile<CreativeConfig> FILE = ConfigFile
            .of(PATH, CreativeConfig.class, CreativeConfig::new)
            .withSanitizer(CreativeConfig::sanitise)
            .withPreserveUnknownFields(true);
    private static volatile CreativeConfig value;

    private CreativeConfigs() {
    }

    public static synchronized CreativeConfig get() {
        CreativeConfig current = value;
        if (current == null) {
            current = FILE.load();
            value = current;
        }
        return current;
    }

    public static synchronized void reload() {
        value = FILE.reload();
    }

    public static synchronized void update(CreativeConfig config) {
        final CreativeConfig sanitized = (config == null ? new CreativeConfig() : config)
                .sanitise();
        FILE.update(sanitized);
        value = sanitized;
    }

    public static Path path() {
        return PATH;
    }
}
