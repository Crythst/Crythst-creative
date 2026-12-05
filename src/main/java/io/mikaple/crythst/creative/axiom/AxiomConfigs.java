package io.mikaple.crythst.creative.axiom;

import io.mikaple.crythst.api.config.ConfigFile;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Lazy singleton for {@link AxiomConfig}. */
public final class AxiomConfigs {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("crythst").resolve("axiom.json");
    private static final ConfigFile<AxiomConfig> FILE = ConfigFile
            .of(PATH, AxiomConfig.class, AxiomConfig::new)
            .withSanitizer(AxiomConfig::sanitise)
            .withPreserveUnknownFields(true);
    private static volatile AxiomConfig value;

    private AxiomConfigs() {
    }

    public static synchronized AxiomConfig get() {
        AxiomConfig current = value;
        if (current == null) {
            current = FILE.load();
            value = current;
        }
        return current;
    }

    public static synchronized void reload() {
        value = FILE.reload();
    }

    public static Path path() {
        return PATH;
    }
}
