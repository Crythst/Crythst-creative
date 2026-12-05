package io.mikaple.crythst.creative.gobrush;

import io.mikaple.crythst.creative.CrythstCreative;
import net.fabricmc.loader.api.FabricLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Built-in procedural heightmaps plus user images from
 * {@code config/crythst/creative/gobrush}.
 */
public final class HeightmapRegistry {
    private static final Map<String, Heightmap> MAPS = new LinkedHashMap<>();
    private static boolean loaded;

    private HeightmapRegistry() {
    }

    public static synchronized void reload() {
        MAPS.clear();
        MAPS.put("sphere", Heightmap.sphere());
        MAPS.put("ball", Heightmap.sphere());
        MAPS.put("dome", Heightmap.dome());
        MAPS.put("bowl", Heightmap.bowl());
        MAPS.put("mountain", Heightmap.mountain());
        MAPS.put("mountain1", Heightmap.mountain());
        MAPS.put("mountain2", Heightmap.mountain());
        MAPS.put("mountain3", Heightmap.mountain());
        MAPS.put("mountains", Heightmap.mountain());
        MAPS.put("mtn", Heightmap.mountain());
        MAPS.put("crater", Heightmap.crater());
        MAPS.put("cliff", Heightmap.cliff());
        MAPS.put("sharpcliff", Heightmap.cliff());
        MAPS.put("hills", Heightmap.hills());
        MAPS.put("plainscliff", Heightmap.cliff());
        MAPS.put("volcano", Heightmap.volcano());
        MAPS.put("smoothsphere", Heightmap.sphere());
        MAPS.put("circle", Heightmap.sphere());
        MAPS.put("cone", Heightmap.cone());
        MAPS.put("plateau", Heightmap.plateau());
        MAPS.put("mesa", Heightmap.plateau());
        MAPS.put("ring", Heightmap.ring());
        MAPS.put("torus", Heightmap.ring());
        MAPS.put("valley", Heightmap.valley());
        MAPS.put("island", Heightmap.island());
        MAPS.put("dunes", Heightmap.dunes());
        MAPS.put("bumps", Heightmap.bumps());
        MAPS.put("spike", Heightmap.spike());
        MAPS.put("ramp", Heightmap.ramp());
        MAPS.put("wave", Heightmap.wave());
        MAPS.put("terrace", Heightmap.terrace());
        MAPS.put("diamond", Heightmap.diamond());
        MAPS.put("cube", Heightmap.cube());
        MAPS.put("canyon", Heightmap.canyon());

        final Path directory = directory();
        try {
            Files.createDirectories(directory);
            try (Stream<Path> files = Files.list(directory)) {
                files.filter(Files::isRegularFile).forEach(file -> {
                    final String name = file.getFileName().toString();
                    final int dot = name.lastIndexOf('.');
                    final String extension = dot < 0 ? "" : name.substring(dot + 1)
                            .toLowerCase(Locale.ROOT);
                    if (!extension.equals("png") && !extension.equals("jpg")
                            && !extension.equals("jpeg")) {
                        return;
                    }
                    try {
                        final BufferedImage image = ImageIO.read(file.toFile());
                        if (image != null) {
                            MAPS.put(name.substring(0, dot).toLowerCase(Locale.ROOT),
                                    Heightmap.fromImage(image));
                        }
                    } catch (IOException error) {
                        CrythstCreative.LOGGER.warn("Could not read GoBrush heightmap {}",
                                file, error);
                    }
                });
            }
        } catch (IOException error) {
            CrythstCreative.LOGGER.warn("Could not scan GoBrush heightmaps in {}", directory,
                    error);
        }
        loaded = true;
    }

    public static synchronized void ensureLoaded() {
        if (!loaded) {
            reload();
        }
    }

    public static synchronized Optional<Heightmap> find(String name) {
        ensureLoaded();
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(MAPS.get(name.trim().toLowerCase(Locale.ROOT)));
    }

    public static synchronized List<String> names() {
        ensureLoaded();
        return MAPS.keySet().stream().sorted().toList();
    }

    public static Path directory() {
        return FabricLoader.getInstance().getConfigDir()
                .resolve("crythst").resolve("creative").resolve("gobrush");
    }
}
