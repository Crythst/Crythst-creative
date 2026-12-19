package io.mikaple.crythst.creative.auth;

import io.mikaple.crythst.api.config.ConfigFile;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Lazy singleton for {@link AuthConfig}. */
public final class AuthConfigs {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("crythst").resolve("auth-settings.json");
    private static final ConfigFile<AuthConfig> FILE = ConfigFile
            .of(PATH, AuthConfig.class, AuthConfig::new)
            .withSanitizer(AuthConfig::sanitise)
            .withPreserveUnknownFields(true);
    private static volatile AuthConfig value;

    private AuthConfigs() {
    }

    public static synchronized AuthConfig get() {
        AuthConfig current = value;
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
